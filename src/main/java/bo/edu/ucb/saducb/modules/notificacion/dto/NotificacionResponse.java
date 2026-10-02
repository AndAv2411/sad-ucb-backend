package bo.edu.ucb.saducb.modules.notificacion.dto;

import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import java.time.OffsetDateTime;

/**
 * {@code actorId} y {@code actorNombre}: quién hizo la acción que se avisa (V44, 2026-10-02). Vienen null en las
 * notificaciones anteriores a esa fecha y en las que genera el propio sistema.
 */
public record NotificacionResponse(
		Long id,
		String mensaje,
		boolean leido,
		Long proyectoId,
		Long faseId,
		OffsetDateTime creadoEn,
		Long actorId,
		String actorNombre) {

	public static NotificacionResponse desde(Notificacion notificacion, String actorNombre) {
		return new NotificacionResponse(
				notificacion.getId(),
				notificacion.getMensaje(),
				notificacion.isLeido(),
				notificacion.getProyectoId(),
				notificacion.getFaseId(),
				notificacion.getCreadoEn(),
				notificacion.getActorId(),
				actorNombre);
	}
}
