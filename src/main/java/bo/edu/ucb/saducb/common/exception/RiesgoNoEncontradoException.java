package bo.edu.ucb.saducb.common.exception;

public class RiesgoNoEncontradoException extends RuntimeException {

	public RiesgoNoEncontradoException(Long id) {
		super("No existe un riesgo con id: " + id);
	}
}
