package bo.edu.ucb.saducb.common.exception;

public class MiembroNoEncontradoException extends RuntimeException {

	public MiembroNoEncontradoException(Long usuarioId, Long proyectoId) {
		super("El usuario " + usuarioId + " no es miembro del proyecto " + proyectoId);
	}
}
