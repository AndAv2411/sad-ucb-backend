package bo.edu.ucb.saducb.common.exception;

public class HallazgoNoEncontradoException extends RuntimeException {

	public HallazgoNoEncontradoException(Long id) {
		super("No existe un hallazgo con id: " + id);
	}
}
