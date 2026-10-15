package bo.edu.ucb.saducb.common.exception;

/** Una sección del cuestionario de la 3.1 que no existe (V61). */
public class SeccionNoEncontradaException extends RuntimeException {

	public SeccionNoEncontradaException(Long id) {
		super("No existe la sección " + id + " del cuestionario.");
	}
}
