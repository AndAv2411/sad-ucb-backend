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
				a.getCreadoEn(),
				a.getActualizadoEn());
	}
}
