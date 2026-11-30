package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.shared.ia.RespaldoNormativo;
import java.util.List;

/**
 * Sugerencias de preguntas de control interno de la IA para la 3.1 (V74). <b>No se guardó nada</b>: cada una se agrega
 * —con su justificación—, se edita o se descarta, y la agregada entra por el alta normal con {@code sugeridoPorIa = true}
 * y queda pendiente de revisión.
 *
 * @param fuentesConsultadas lo que la IA leyó del proyecto, en palabras (perfil, entendimiento del ciclo, …)
 * @param normasConsultadas las fuentes de la base de conocimientos que se le entregaron, sin repetir
 */
public record SugerenciasPreguntaControlResponse(
		List<Sugerencia> sugerencias,
		List<String> fuentesConsultadas,
		List<String> normasConsultadas,
		RespaldoNormativo respaldo,
		String modelo) {

	/** El texto de la pregunta y su fuente, más el porqué, que se muestra y no se guarda. */
	public record Sugerencia(String pregunta, String fuente, String justificacion) {
	}
}
