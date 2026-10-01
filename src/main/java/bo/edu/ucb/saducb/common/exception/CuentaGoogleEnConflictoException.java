package bo.edu.ucb.saducb.common.exception;

/** Hay una cuenta con ese correo, pero no se puede vincular a esta cuenta de Google sin más (409). */
public class CuentaGoogleEnConflictoException extends RuntimeException {

	public CuentaGoogleEnConflictoException(String mensaje) {
		super(mensaje);
	}
}
