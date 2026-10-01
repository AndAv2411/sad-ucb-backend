package bo.edu.ucb.saducb.common.exception;

/** El ID token de Google no pasó la verificación, o no trae un correo verificado (401). */
public class CredencialGoogleInvalidaException extends RuntimeException {

	public CredencialGoogleInvalidaException(String mensaje) {
		super(mensaje);
	}
}
