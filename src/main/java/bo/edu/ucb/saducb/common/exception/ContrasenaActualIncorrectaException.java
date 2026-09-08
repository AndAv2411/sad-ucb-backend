package bo.edu.ucb.saducb.common.exception;

public class ContrasenaActualIncorrectaException extends RuntimeException {

	public ContrasenaActualIncorrectaException() {
		super("La contraseña actual no es correcta.");
	}
}
