package bo.edu.ucb.saducb.common.exception;

public class InvitacionYaExisteException extends RuntimeException {

	public InvitacionYaExisteException(Long usuarioId, Long proyectoId) {
		super("Ya hay una invitación pendiente para el usuario " + usuarioId + " en el proyecto " + proyectoId);
	}
}
