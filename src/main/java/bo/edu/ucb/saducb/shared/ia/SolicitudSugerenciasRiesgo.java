package bo.edu.ucb.saducb.shared.ia;

import java.util.List;
import java.util.Map;

/**
 * Lo que se le manda al servicio de IA en {@code POST /ia/sugerir-riesgos}. Todo el texto va <b>ya enmascarado</b>
 * (ver {@link Enmascarador}): este record es lo único que sale del backend hacia la IA.
 *
 * @param perfilEntidad claves en snake_case, las que espera el servicio: sector_economico, actividad_principal,
 *     estructura_propiedad, principales_clientes, marco_regulatorio, marco_normativo, factores_economicos,
 *     objetivos_estrategias
 * @param ciclos los nombres de los ciclos de auditoría del proyecto: la IA cuelga cada riesgo de uno (V35)
 * @param contexto materialidad, alcance, hallazgos y observaciones (ver {@code ContextoDelProyecto}); puede ser vacío
 */
public record SolicitudSugerenciasRiesgo(
		long proyectoId,
		Map<String, String> perfilEntidad,
		List<Cuestionario> cuestionarios,
		List<String> riesgosExistentes,
		int maximo,
		int topK,
		Map<String, Object> contexto,
		List<String> ciclos,
		/** Documentos de la base que no se consultan: los limitados a otros usos (V60). */
		List<Long> excluirDocumentos) {

	public record Cuestionario(String nombre, String texto) {
	}
}
