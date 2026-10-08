package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.shared.ia.RespaldoNormativo;
import java.util.List;

/**
 * Sugerencias de la IA para la matriz de riesgos (4.3). <b>No se guardó nada</b>: cada sugerencia se acepta, se
 * edita o se descarta en la pantalla, y la que se acepta entra por el alta normal de riesgos con
 * {@code sugeridoPorIa = true} (candado pedagógico, HANDOFF.md §7).
 *
 * @param cuestionariosLeidos los archivos de 3.1 que la IA leyó, por nombre
 * @param cuestionariosOmitidos los que no pudo leer y por qué (una imagen, un .xls viejo, un PDF escaneado)
 * @param normasConsultadas las normas de donde salieron los fragmentos recuperados, sin repetir
 * @param contextoRecortado si el perfil o los cuestionarios no entraron enteros en lo que el modelo puede leer
 * @param fuentesConsultadas lo demás que leyó la IA del proyecto (materialidad, alcance, hallazgos, observaciones)
 */
public record SugerenciasRiesgoResponse(
		List<Sugerencia> sugerencias,
		List<String> cuestionariosLeidos,
		List<CuestionarioOmitido> cuestionariosOmitidos,
		List<String> normasConsultadas,
		/** Cuánto respaldo normativo tuvo la consulta (2026-10-08): sin base, la IA sugiere igual y no cita. */
		RespaldoNormativo respaldo,
		boolean contextoRecortado,
		List<String> fuentesConsultadas,
		String modelo) {

	/** Los mismos campos que el alta de un riesgo, más la justificación, que se muestra y no se guarda. */
	public record Sugerencia(
			String descripcion,
			/** El ciclo del proyecto que eligió la IA; null si no eligió ninguno o el proyecto no tiene ciclos. */
			Long cicloId,
			String cicloNombre,
			Short impacto,
			Short probabilidad,
			String referenciaNia,
			/** De dónde sale el riesgo: se muestra y no se guarda. */
			String justificacion,
			/** Por qué ese impacto y esa probabilidad: se propone y, si se acepta, se guarda con el riesgo. */
			String justificacionNivel) {
	}

	public record CuestionarioOmitido(String nombreArchivo, String motivo) {
	}
}
