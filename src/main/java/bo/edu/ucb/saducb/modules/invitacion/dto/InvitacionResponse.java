package bo.edu.ucb.saducb.modules.invitacion.dto;

import bo.edu.ucb.saducb.modules.invitacion.entity.EstadoInvitacion;
import bo.edu.ucb.saducb.modules.invitacion.entity.InvitacionProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import java.time.OffsetDateTime;

public record InvitacionResponse(
		Long id,
		Long proyectoId,
		String proyectoNombre,
		String invitadoPorNombre,
		Long usuarioInvitadoId,
		String usuarioInvitadoNombre,
		String usuarioInvitadoEmail,
		RolProyecto rolPropuesto,
		EstadoInvitacion estado,
		OffsetDateTime creadoEn,
		OffsetDateTime respondidoEn) {

	public static InvitacionResponse desde(
			InvitacionProyecto invitacion, String proyectoNombre, String invitadoPorNombre, String usuarioInvitadoNombre, String usuarioInvitadoEmail) {
		return new InvitacionResponse(
				invitacion.getId(),
				invitacion.getProyectoId(),
				proyectoNombre,
				invitadoPorNombre,
				invitacion.getUsuarioInvitadoId(),
				usuarioInvitadoNombre,
				usuarioInvitadoEmail,
				invitacion.getRolPropuesto(),
				invitacion.getEstado(),
				invitacion.getCreadoEn(),
				invitacion.getRespondidoEn());
	}
}
