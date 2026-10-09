package bo.edu.ucb.saducb.modules.asunto.dto;

import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import java.time.OffsetDateTime;

/** Un asunto clave de la 5.1. Los tres campos llegan null mientras no se escriban. */
public record AsuntoClaveResponse(
		Long id,
		Long faseId,
		String titulo,
		String practicaEmpresa,
		String criterioNormativo,
		String respuestaAuditor,
		/** La norma o el documento del diccionario que lo respalda (V56). */
		String fuente,
		/** Aceptado de una sugerencia de la IA (V56). */
		boolean sugeridoPorIa,
		/** Aceptado de una sugerencia sin una fuente de la base de conocimientos (V56). */
		boolean sinRespaldoNormativo,
		String justificacionAceptacion,
		OffsetDateTime creadoEn,
		/** Para el bloqueo optimista al editar: se devuelve tal cual en el PUT. */
		OffsetDateTime version) {

	public static AsuntoClaveResponse desde(AsuntoClave a) {
		return new AsuntoClaveResponse(
				a.getId(),
				a.getFaseId(),
				a.getTitulo(),
				a.getPracticaEmpresa(),
				a.getCriterioNormativo(),
				a.getRespuestaAuditor(),
				a.getFuente(),
				a.isSugeridoPorIa(),
				a.isSinRespaldoNormativo(),
				a.getJustificacionAceptacion(),
				a.getCreadoEn(),
				a.getActualizadoEn());
	}
}
