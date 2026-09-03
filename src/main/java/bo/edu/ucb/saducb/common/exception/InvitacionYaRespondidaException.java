package bo.edu.ucb.saducb.common.exception;

import bo.edu.ucb.saducb.modules.invitacion.entity.EstadoInvitacion;

public class InvitacionYaRespondidaException extends RuntimeException {

	public InvitacionYaRespondidaException(Long id, EstadoInvitacion estado) {
		super("La invitación " + id + " ya fue respondida (estado: " + estado + ")");
	}
}
