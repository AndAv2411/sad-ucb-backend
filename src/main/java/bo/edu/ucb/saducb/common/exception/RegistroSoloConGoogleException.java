package bo.edu.ucb.saducb.common.exception;

/**
 * El registro con contraseña está apagado (sad-ucb.registro.con-password, revisión del 2026-11-29): no comprobaba que la
 * persona fuera dueña del correo. Las cuentas nuevas se crean con Google (403).
 */
public class RegistroSoloConGoogleException extends RuntimeException {

	public RegistroSoloConGoogleException() {
		super("Las cuentas nuevas se crean con «Continuar con Google» y tu correo institucional.");
	}
}
