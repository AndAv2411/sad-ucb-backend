package bo.edu.ucb.saducb.modules.dashboard.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardGerencialResponse;
import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardGerencialResponse.Desempeno;
import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardGerencialResponse.ProyectosDelPeriodo;
import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardGerencialResponse.SubFaseGerencial;
import bo.edu.ucb.saducb.modules.fase.FaseCatalogo;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El panel gerencial del administrador (B3, 2026-10-05): proyectos por período y estado, el estado de cada sub-fase en
 * todos los proyectos y dónde se concentran las observaciones. Todo se suma en la base, con tres consultas agrupadas:
 * no se cargan proyectos ni fases en memoria.
 *
 * <p>El filtro de período se arma con fragmentos fijos de SQL; el valor va siempre como parámetro.
 */
@Service
public class DashboardGerencialService {

	private static final Pattern PERIODO = Pattern.compile("^\\d{4}-[12]$");
	private static final String SIN_PERIODO = "SIN_PERIODO";

	private final NamedParameterJdbcTemplate jdbc;

	public DashboardGerencialService(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	public DashboardGerencialResponse obtener(String periodo) {
		MapSqlParameterSource parametros = new MapSqlParameterSource();
		String filtro = filtroDePeriodo(periodo, parametros);

		List<String> periodos = jdbc.queryForList(
				"SELECT DISTINCT periodo FROM proyecto WHERE periodo IS NOT NULL ORDER BY periodo DESC",
				new MapSqlParameterSource(),
				String.class);

		// Proyectos por período y estado. LinkedHashMap: el orden de la consulta (período descendente, sin período al final).
		Map<String, Map<String, Long>> porPeriodo = new LinkedHashMap<>();
		long[] total = {0};
		jdbc.query(
				"SELECT p.periodo, p.estado, COUNT(*) AS cantidad FROM proyecto p WHERE " + filtro
						+ " GROUP BY p.periodo, p.estado ORDER BY p.periodo DESC NULLS LAST, p.estado",
				parametros,
				fila -> {
					String clave = fila.getString("periodo");
					long cantidad = fila.getLong("cantidad");
					porPeriodo.computeIfAbsent(clave, k -> new LinkedHashMap<>()).put(fila.getString("estado"), cantidad);
					total[0] += cantidad;
				});
		List<ProyectosDelPeriodo> proyectos = new ArrayList<>();
		porPeriodo.forEach((p, conteos) -> proyectos.add(new ProyectosDelPeriodo(p, conteos)));

		// Estado de cada sub-fase en todos los proyectos. Sin estado es «Por iniciar».
		Map<String, Map<String, Long>> estadosPorCodigo = new HashMap<>();
		jdbc.query(
				"SELECT f.codigo, COALESCE(f.estado, 'POR_INICIAR') AS estado, COUNT(*) AS cantidad "
						+ "FROM fase f JOIN proyecto p ON p.id = f.proyecto_id WHERE " + filtro
						+ " GROUP BY f.codigo, COALESCE(f.estado, 'POR_INICIAR')",
				parametros,
				fila -> {
					estadosPorCodigo
							.computeIfAbsent(fila.getString("codigo"), k -> new LinkedHashMap<>())
							.put(fila.getString("estado"), fila.getLong("cantidad"));
				});

		// Las observaciones: cada paso a OBSERVADO del historial.
		Map<String, long[]> observaciones = new HashMap<>();
		jdbc.query(
				"SELECT f.codigo, COUNT(*) AS observaciones, COUNT(DISTINCT f.proyecto_id) AS proyectos "
						+ "FROM fase_historial h JOIN fase f ON f.id = h.fase_id JOIN proyecto p ON p.id = f.proyecto_id "
						+ "WHERE h.estado_nuevo = 'OBSERVADO' AND " + filtro + " GROUP BY f.codigo",
				parametros,
				fila -> {
					observaciones.put(
							fila.getString("codigo"), new long[] {fila.getLong("observaciones"), fila.getLong("proyectos")});
				});

		List<SubFaseGerencial> subFases = FaseCatalogo.SUB_FASES.stream()
				.map(d -> {
					long[] obs = observaciones.getOrDefault(d.codigo(), new long[] {0, 0});
					return new SubFaseGerencial(
							d.codigo(), d.nombre(), estadosPorCodigo.getOrDefault(d.codigo(), Map.of()), obs[0], obs[1]);
				})
				.toList();

		// El desempeño por la nota: solo conteos y el promedio, nunca quién.
		Map<String, Long> porTramo = new LinkedHashMap<>();
		for (String tramo : List.of("REPROBADO", "REGULAR", "BUENO", "EXCELENTE")) {
			porTramo.put(tramo, 0L);
		}
		jdbc.query(
				"SELECT CASE WHEN e.nota < 60 THEN 'REPROBADO' WHEN e.nota <= 70 THEN 'REGULAR' "
						+ "WHEN e.nota <= 85 THEN 'BUENO' ELSE 'EXCELENTE' END AS tramo, COUNT(*) AS cantidad "
						+ "FROM evaluacion e JOIN proyecto p ON p.id = e.proyecto_id WHERE e.nota IS NOT NULL AND " + filtro
						+ " GROUP BY 1",
				parametros,
				fila -> {
					porTramo.put(fila.getString("tramo"), fila.getLong("cantidad"));
				});
		BigDecimal promedio = jdbc.queryForObject(
				"SELECT ROUND(AVG(e.nota), 2) FROM evaluacion e JOIN proyecto p ON p.id = e.proyecto_id "
						+ "WHERE e.nota IS NOT NULL AND " + filtro,
				parametros,
				BigDecimal.class);
		long evaluaciones = porTramo.values().stream().mapToLong(Long::longValue).sum();

		return new DashboardGerencialResponse(
				periodo, total[0], periodos, proyectos, subFases, new Desempeno(evaluaciones, promedio, porTramo));
	}

	/** El `WHERE` del período: todos, los sin período, o uno; el valor siempre como parámetro. */
	private static String filtroDePeriodo(String periodo, MapSqlParameterSource parametros) {
		if (periodo == null || periodo.isBlank()) {
			return "TRUE";
		}
		if (SIN_PERIODO.equals(periodo)) {
			return "p.periodo IS NULL";
		}
		if (!PERIODO.matcher(periodo).matches()) {
			throw new CampoInvalidoException("periodo", "tiene que ser AAAA-1, AAAA-2 o SIN_PERIODO");
		}
		parametros.addValue("periodo", periodo);
		return "p.periodo = :periodo";
	}
}
