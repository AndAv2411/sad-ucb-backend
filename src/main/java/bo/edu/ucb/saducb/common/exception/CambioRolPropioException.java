package bo.edu.ucb.saducb.common.exception;

public class CambioRolPropioException extends RuntimeException {

	public CambioRolPropioException(Long proyectoId) {
		super("No puedes cambiar tu propio rol en el proyecto " + proyectoId + " — pídele a otro revisor que lo haga.");
	}
}
