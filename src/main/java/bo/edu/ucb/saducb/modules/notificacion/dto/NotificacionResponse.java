package bo.edu.ucb.saducb.modules.notificacion.dto;

import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import java.time.OffsetDateTime;

public record NotificacionResponse(
		Long id, String mensaje, boolean leido, Long proyectoId, Long faseId, OffsetDateTime creadoEn) {

	public static NotificacionResponse desde(Notificacion notificacion) {
		return new NotificacionResponse(
				notificacion.getId(),
				notificacion.getMensaje(),
				notificacion.isLeido(),
				notificacion.getProyectoId(),
				notificacion.getFaseId(),
				notificacion.getCreadoEn());
	}
}
