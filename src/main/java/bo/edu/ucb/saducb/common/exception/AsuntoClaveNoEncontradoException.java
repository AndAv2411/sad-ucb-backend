package bo.edu.ucb.saducb.common.exception;

public class AsuntoClaveNoEncontradoException extends RuntimeException {

	public AsuntoClaveNoEncontradoException(Long id) {
		super("No existe un asunto clave con id: " + id);
	}
}
