package bo.edu.ucb.saducb.common.exception;

public class EntregableDuplicadoException extends RuntimeException {

	public EntregableDuplicadoException(String tipoEntregable) {
		super("El tipo de entregable está duplicado en el request: " + tipoEntregable);
	}
}
