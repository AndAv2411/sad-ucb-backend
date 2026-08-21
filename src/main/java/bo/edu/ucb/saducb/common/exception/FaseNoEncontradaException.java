package bo.edu.ucb.saducb.common.exception;

public class FaseNoEncontradaException extends RuntimeException {

	public FaseNoEncontradaException(Long id) {
		super("No existe una fase con id: " + id);
	}
}
