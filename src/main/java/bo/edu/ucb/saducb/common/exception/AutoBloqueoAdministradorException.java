package bo.edu.ucb.saducb.common.exception;

/**
 * Nadie puede dejarse a sí mismo fuera de la administración del sistema. A diferencia de
 * {@code UltimoMiembroException} (último miembro de un proyecto) o {@code BalanceMinimoRolException}
 * (balance de roles de proyecto), acá el punto de fallo es a nivel sistema completo: quien se
 * desactiva, se degrada o se elimina a sí mismo pierde el acceso en el acto, y si además era el
 * último ADMINISTRADOR activo nadie puede volver a administrar la aplicación sin editar la base a
 * mano o reiniciar el servidor con el rescate de {@code AdminBootstrapRunner}.
 *
 * <p>Puede haber <b>varios</b> administradores — de hecho conviene: un administrador único es un
 * punto de falla, y el rescate exige reiniciar el servidor. Lo que esta excepción protege no es la
 * unicidad, es que la acción de uno no lo deje a él mismo afuera.
 */
public class AutoBloqueoAdministradorException extends RuntimeException {

	public AutoBloqueoAdministradorException(String mensaje) {
		super(mensaje);
	}
}
