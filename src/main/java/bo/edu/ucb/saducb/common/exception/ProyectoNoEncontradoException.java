package bo.edu.ucb.saducb.common.exception;

public class ProyectoNoEncontradoException extends RuntimeException {

	public ProyectoNoEncontradoException(Long id) {
		super("No existe un proyecto con id: " + id);
	}
}
