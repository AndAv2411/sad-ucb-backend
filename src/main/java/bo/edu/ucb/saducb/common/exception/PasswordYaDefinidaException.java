package bo.edu.ucb.saducb.common.exception;

/** Se pidió definir una contraseña en una cuenta que ya tiene una (409). */
public class PasswordYaDefinidaException extends RuntimeException {

	public PasswordYaDefinidaException() {
		super("Tu cuenta ya tiene contraseña. Para cambiarla, usa la contraseña actual.");
	}
}
