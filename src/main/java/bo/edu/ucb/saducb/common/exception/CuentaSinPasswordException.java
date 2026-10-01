package bo.edu.ucb.saducb.common.exception;

/** La cuenta entra con Google y no tiene contraseña que cambiar (409). */
public class CuentaSinPasswordException extends RuntimeException {

	public CuentaSinPasswordException() {
		super("Tu cuenta entra con Google y no tiene contraseña. Si quieres una, defínela confirmando con Google.");
	}
}
