package bo.edu.ucb.saducb.common.exception;

/**
 * El sistema opera con un único SUPERADMIN — a diferencia de {@code UltimoMiembroException}
 * (último miembro de un proyecto) o {@code BalanceMinimoRolException} (balance de roles de
 * proyecto), acá el punto de fallo es a nivel sistema completo: si el único SUPERADMIN se
 * desactiva, se degrada o se elimina a sí mismo, nadie puede volver a administrar la aplicación sin
 * editar la base de datos a mano.
 */
public class AutoBloqueoSuperadminException extends RuntimeException {

	public AutoBloqueoSuperadminException(String mensaje) {
		super(mensaje);
	}
}
