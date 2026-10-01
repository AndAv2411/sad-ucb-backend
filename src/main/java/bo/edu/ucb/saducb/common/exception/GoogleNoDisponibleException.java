package bo.edu.ucb.saducb.common.exception;

/** El inicio de sesión con Google no está habilitado, o no se pudo hablar con Google (503). */
public class GoogleNoDisponibleException extends RuntimeException {

	public GoogleNoDisponibleException(String mensaje) {
		super(mensaje);
	}
}
