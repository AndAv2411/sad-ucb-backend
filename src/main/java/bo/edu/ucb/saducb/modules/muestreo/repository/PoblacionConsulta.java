package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ColumnaFiltrable;
import bo.edu.ucb.saducb.modules.muestreo.dto.CondicionFiltro;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * La población filtrada, ordenada y paginada para mostrarla (2026-10-02, B6 del Dr. Mendoza: «filtrar y ordenar la
 * población»). SQL armado acá y no en JPQL porque las columnas del Excel viven en el JSONB {@code datos}, y para
 * compararlas hacen falta los operadores de PostgreSQL ({@code ->}, {@code ->>}, {@code jsonb_typeof}).
 *
 * <p><b>Nada de lo que escribe el usuario entra al texto del SQL.</b> Los valores, los índices de columna y los
 * patrones van como parámetros; lo único que se concatena es una columna real de una lista fija
 * ({@code FiltrosDePoblacion.columna}) y la dirección del orden, que es {@code ASC} o {@code DESC}.
 *
 * <p>Cómo compara cada cosa:
 * <ul>
 * <li><b>Texto:</b> sin distinguir mayúsculas, sobre el texto tal como se guardó; una celda vacía cuenta como texto
 * vacío (no contiene nada, y sí «no contiene» cualquier cosa). Los {@code %}, {@code _} y {@code !} que escriba el
 * usuario se buscan literales ({@code LIKE ... ESCAPE '!'}).</li>
 * <li><b>Números:</b> una celda del Excel que no es un número (texto o vacía) no cumple ninguna comparación. El
 * {@code CASE} no es decorativo: PostgreSQL no garantiza el orden en que evalúa un {@code AND}, y sin él podría
 * intentar convertir a número un texto y fallar.</li>
 * <li><b>Orden:</b> las columnas del Excel se ordenan por el valor JSONB, que compara números como números y textos
 * como textos; las celdas vacías van al final en los dos sentidos. A igual valor, por número de registro.</li>
 * </ul>
 */
@Repository
public class PoblacionConsulta {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String COLUMNAS =
			"p.id, p.posicion, p.numero_fila, p.codigo, p.cliente, p.saldo, p.seleccionado, CAST(p.datos AS text) AS datos";

	private final NamedParameterJdbcTemplate jdbc;

	public PoblacionConsulta(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Qué se pide: el muestreo, los filtros, el orden y la página. {@code busqueda} vacía si no hay. */
	public record Pedido(
			Long muestreoId,
			boolean soloPartidas,
			String busqueda,
			List<CondicionFiltro> condiciones,
			ColumnaFiltrable ordenarPor,
			boolean descendente,
			int pagina,
			int tamano) {
	}

	/** Una página y el total de lo que cumple los filtros. */
	public record Pagina(List<PoblacionElementoResponse> elementos, long total) {
	}

	public Pagina buscar(Pedido pedido) {
		MapSqlParameterSource parametros = new MapSqlParameterSource("muestreoId", pedido.muestreoId());
		String donde = donde(pedido, parametros);
		Long total = jdbc.queryForObject("SELECT count(*) FROM poblacion_elemento p" + donde, parametros, Long.class);
		parametros.addValue("limite", pedido.tamano());
		parametros.addValue("desde", (long) pedido.pagina() * pedido.tamano());
		List<PoblacionElementoResponse> elementos = jdbc.query(
				"SELECT " + COLUMNAS + " FROM poblacion_elemento p" + donde + orden(pedido, parametros)
						+ " LIMIT :limite OFFSET :desde",
				parametros,
				PoblacionConsulta::registro);
		return new Pagina(elementos, total == null ? 0 : total);
	}

	private static String donde(Pedido pedido, MapSqlParameterSource parametros) {
		StringBuilder sql = new StringBuilder(" WHERE p.muestreo_id = :muestreoId");
		if (pedido.soloPartidas()) sql.append(" AND p.seleccionado = true");
		if (!pedido.busqueda().isEmpty()) {
			// Un número busca además ese registro; -1 no existe, así que con texto la comparación no encuentra nada.
			sql.append(" AND (p.posicion = :posicionBuscada"
					+ " OR LOWER(COALESCE(p.codigo, '')) LIKE :patronBusqueda ESCAPE '!'"
					+ " OR LOWER(COALESCE(p.cliente, '')) LIKE :patronBusqueda ESCAPE '!')");
			String texto = pedido.busqueda();
			parametros.addValue("posicionBuscada", texto.matches("[0-9]{1,9}") ? Integer.parseInt(texto) : -1);
			parametros.addValue("patronBusqueda", "%" + escaparLike(texto.toLowerCase(Locale.ROOT)) + "%");
		}
		for (int k = 0; k < pedido.condiciones().size(); k++) {
			sql.append(" AND ").append(condicion(pedido.condiciones().get(k), k, parametros));
		}
		return sql.toString();
	}

	private static String condicion(CondicionFiltro c, int k, MapSqlParameterSource parametros) {
		String indice = "i" + k;
		String valor = ":v" + k;
		if (c.columna().indiceDatos() != null) parametros.addValue(indice, c.columna().indiceDatos());
		if (c.numero() != null) {
			parametros.addValue("v" + k, c.numero());
			String numero = comoNumero(c.columna(), indice);
			return switch (c.modo()) {
				case IGUAL -> numero + " = " + valor;
				case MAYOR -> numero + " > " + valor;
				case MAYOR_O_IGUAL -> numero + " >= " + valor;
				case MENOR -> numero + " < " + valor;
				case MENOR_O_IGUAL -> numero + " <= " + valor;
				default -> throw new IllegalStateException("Modo de texto con un número: " + c.modo());
			};
		}
		String texto = comoTexto(c.columna(), indice);
		String escapado = escaparLike(c.texto());
		return switch (c.modo()) {
			case CONTIENE -> {
				parametros.addValue("v" + k, "%" + escapado + "%");
				yield texto + " LIKE " + valor + " ESCAPE '!'";
			}
			case EMPIEZA -> {
				parametros.addValue("v" + k, escapado + "%");
				yield texto + " LIKE " + valor + " ESCAPE '!'";
			}
			case NO_CONTIENE -> {
				parametros.addValue("v" + k, "%" + escapado + "%");
				yield texto + " NOT LIKE " + valor + " ESCAPE '!'";
			}
			case IGUAL -> {
				parametros.addValue("v" + k, c.texto());
				yield texto + " = " + valor;
			}
			default -> throw new IllegalStateException("Modo numérico sin número: " + c.modo());
		};
	}

	/** El texto de la columna, en minúsculas y con lo vacío como texto vacío. */
	private static String comoTexto(ColumnaFiltrable col, String indice) {
		return col.indiceDatos() != null
				? "LOWER(COALESCE(p.datos ->> :" + indice + ", ''))"
				: "LOWER(COALESCE(CAST(" + col.sqlFijo() + " AS text), ''))";
	}

	/** El número de la columna; NULL si la celda no es un número. */
	private static String comoNumero(ColumnaFiltrable col, String indice) {
		return col.indiceDatos() != null
				? "(CASE WHEN jsonb_typeof(p.datos -> :" + indice + ") = 'number'"
						+ " THEN CAST(p.datos ->> :" + indice + " AS numeric) END)"
				: col.sqlFijo();
	}

	private static String orden(Pedido pedido, MapSqlParameterSource parametros) {
		String direccion = pedido.descendente() ? "DESC" : "ASC";
		ColumnaFiltrable col = pedido.ordenarPor();
		if (col.indiceDatos() != null) {
			parametros.addValue("indiceOrden", col.indiceDatos());
			return " ORDER BY (CASE WHEN jsonb_typeof(p.datos -> :indiceOrden) IN ('number', 'string', 'boolean')"
					+ " THEN 0 ELSE 1 END), p.datos -> :indiceOrden " + direccion + ", p.posicion ASC";
		}
		return " ORDER BY " + col.sqlFijo() + " " + direccion + " NULLS LAST, p.posicion ASC";
	}

	/**
	 * El texto tal cual dentro de un {@code LIKE} con {@code ESCAPE '!'}: sus {@code %}, {@code _} y {@code !} no son
	 * comodines (sin esto, buscar «10%» encontraba todo lo que contuviera «10»). El {@code !} y no la barra invertida,
	 * que dentro de un literal de Java habría que escapar dos veces.
	 */
	public static String escaparLike(String texto) {
		return texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
	}

	@SuppressWarnings("unchecked")
	private static PoblacionElementoResponse registro(ResultSet rs, int fila) throws SQLException {
		String datos = rs.getString("datos");
		return new PoblacionElementoResponse(
				rs.getLong("id"),
				rs.getInt("posicion"),
				rs.getObject("numero_fila", Long.class),
				rs.getString("codigo"),
				rs.getString("cliente"),
				rs.getBigDecimal("saldo"),
				rs.getBoolean("seleccionado"),
				datos == null ? null : (List<Object>) JSON.readValue(datos, List.class));
	}
}
