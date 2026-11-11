package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.NaturalezaEntidadRepository;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * El perfil de la entidad que va a la IA: lo escrito en 1.1 (entorno externo) y 1.2 (naturaleza de la entidad),
 * enmascarado y con las claves en snake_case que espera el servicio. Lo usan las sugerencias de riesgos (4.3) y, desde
 * el 2026-10-08, las de asuntos clave (5.1). Desde el 2026-11-11 suma los apartados de V69: el cumplimiento de leyes y
 * regulaciones (NIA 250) de la 1.1, y el entorno de TI y las partes relacionadas de la 1.2.
 */
@Component
public class PerfilDeLaEntidad {

	private final EntornoExternoRepository entornoExternoRepository;
	private final NaturalezaEntidadRepository naturalezaEntidadRepository;

	public PerfilDeLaEntidad(
			EntornoExternoRepository entornoExternoRepository, NaturalezaEntidadRepository naturalezaEntidadRepository) {
		this.entornoExternoRepository = entornoExternoRepository;
		this.naturalezaEntidadRepository = naturalezaEntidadRepository;
	}

	/** Solo los campos escritos: vacío si 1.1 y 1.2 no tienen nada. */
	public Map<String, String> armar(Map<String, Long> faseIdPorCodigo, Enmascarador enmascarador) {
		EntornoExterno entorno = buscar(faseIdPorCodigo.get("1.1"), entornoExternoRepository::findByFaseId);
		NaturalezaEntidad naturaleza = buscar(faseIdPorCodigo.get("1.2"), naturalezaEntidadRepository::findByFaseId);
		Map<String, String> perfil = new LinkedHashMap<>();
		if (entorno != null) {
			agregar(perfil, "sector_economico", entorno.getSectorEconomico(), enmascarador);
			agregar(perfil, "marco_regulatorio", entorno.getMarcoRegulatorio(), enmascarador);
			agregar(perfil, "marco_normativo", entorno.getMarcoNormativo(), enmascarador);
			agregar(perfil, "factores_economicos", entorno.getFactoresEconomicosActuales(), enmascarador);
			agregar(perfil, "objetivos_estrategias", entorno.getObjetivosEstrategias(), enmascarador);
			agregar(perfil, "cumplimiento_leyes", entorno.getCumplimientoLeyes(), enmascarador);
		}
		if (naturaleza != null) {
			agregar(perfil, "actividad_principal", naturaleza.getActividadPrincipal(), enmascarador);
			agregar(perfil, "estructura_propiedad", naturaleza.getEstructuraPropiedad(), enmascarador);
			agregar(perfil, "principales_clientes", naturaleza.getPrincipalesClientes(), enmascarador);
			agregar(perfil, "entorno_ti", naturaleza.getEntornoTi(), enmascarador);
			agregar(perfil, "partes_relacionadas", naturaleza.getPartesRelacionadas(), enmascarador);
		}
		return perfil;
	}

	private static <T> T buscar(Long faseId, Function<Long, Optional<T>> buscador) {
		return faseId == null ? null : buscador.apply(faseId).orElse(null);
	}

	private static void agregar(Map<String, String> perfil, String clave, String valor, Enmascarador enmascarador) {
		if (valor != null && !valor.isBlank()) {
			perfil.put(clave, enmascarador.enmascarar(valor));
		}
	}
}
