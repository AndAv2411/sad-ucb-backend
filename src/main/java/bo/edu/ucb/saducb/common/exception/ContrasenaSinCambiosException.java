package bo.edu.ucb.saducb.common.exception;

public class ContrasenaSinCambiosException extends RuntimeException {

	public ContrasenaSinCambiosException() {
		super("La contraseña nueva debe ser distinta de la actual.");
	}
}
