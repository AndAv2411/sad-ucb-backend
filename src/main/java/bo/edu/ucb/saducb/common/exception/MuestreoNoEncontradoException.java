package bo.edu.ucb.saducb.common.exception;

public class MuestreoNoEncontradoException extends RuntimeException {

	public MuestreoNoEncontradoException(Long faseId) {
		super("No existe un muestreo para la fase con id: " + faseId);
	}
}
