package bo.edu.ucb.saducb.common.exception;

public class UltimoMiembroException extends RuntimeException {

	public UltimoMiembroException(Long proyectoId) {
		super("No se puede quitar al último miembro del proyecto " + proyectoId);
	}
}
