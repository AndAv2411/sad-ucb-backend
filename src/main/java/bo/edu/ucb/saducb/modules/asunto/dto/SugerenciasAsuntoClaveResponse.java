package bo.edu.ucb.saducb.modules.asunto.dto;

import bo.edu.ucb.saducb.shared.ia.RespaldoNormativo;
import java.util.List;

/**
 * Sugerencias de asuntos clave de la IA para la 5.1 (B7c). <b>No se guardó nada</b>: cada una se acepta —con su
 * justificación—, se edita o se descarta, y la aceptada entra por el alta normal con {@code sugeridoPorIa = true}.
 *
 * @param fuentesConsultadas lo que la IA leyó del proyecto, en palabras (perfil, riesgos, materialidad, …)
 * @param normasConsultadas las fuentes de la base de conocimientos que se le entregaron, sin repetir
 */
public record SugerenciasAsuntoClaveResponse(
		List<Sugerencia> sugerencias,
		List<String> fuentesConsultadas,
		List<String> normasConsultadas,
		RespaldoNormativo respaldo,
		String modelo) {

	/** Los campos del alta de un asunto clave, más el porqué, que se muestra y no se guarda. */
	public record Sugerencia(
			String titulo,
			String practicaEmpresa,
			/** Null si la IA nombró una norma que no estaba en lo que se le entregó: lo escribe el estudiante. */
			String criterioNormativo,
			String respuestaAuditor,
			String fuente,
			String justificacion) {
	}
}
