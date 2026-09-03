package bo.edu.ucb.saducb.common.exception;

public class InvitacionNoEncontradaException extends RuntimeException {

	public InvitacionNoEncontradaException(Long id) {
		super("No existe una invitación con id: " + id);
	}
}
