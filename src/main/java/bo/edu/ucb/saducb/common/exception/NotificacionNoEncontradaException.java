package bo.edu.ucb.saducb.common.exception;

public class NotificacionNoEncontradaException extends RuntimeException {

	public NotificacionNoEncontradaException(Long id) {
		super("No existe una notificación con id: " + id + " para el usuario autenticado");
	}
}
