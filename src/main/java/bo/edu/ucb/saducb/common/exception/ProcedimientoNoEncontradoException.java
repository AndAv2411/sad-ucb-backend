package bo.edu.ucb.saducb.common.exception;

public class ProcedimientoNoEncontradoException extends RuntimeException {

	public ProcedimientoNoEncontradoException(Long id) {
		super("No existe un procedimiento con id: " + id);
	}
}
