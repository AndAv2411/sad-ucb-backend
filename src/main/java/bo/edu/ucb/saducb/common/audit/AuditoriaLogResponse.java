package bo.edu.ucb.saducb.common.audit;

import java.time.OffsetDateTime;

/**
 * Una entrada de la bitácora, como la lee la pantalla de administración.
 *
 * <p>{@code usuarioEmail} no sale de una relación JPA: {@code auditoria_log.usuario_id} es una
 * columna suelta a propósito —la bitácora sobrevive al borrado de lo que describe— y el servicio
 * resuelve los correos por página. Puede venir en {@code null} si esa cuenta ya no existe, y la
 * fila sigue valiendo: el id queda igual.
 */
public record AuditoriaLogResponse(
		Long id,
		Long usuarioId,
		String usuarioEmail,
		Long proyectoId,
		String accion,
		String detalle,
		OffsetDateTime creadoEn) {
}
