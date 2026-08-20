package bo.edu.ucb.saducb.common.exception;

public class MiembroYaExisteException extends RuntimeException {

	public MiembroYaExisteException(Long usuarioId, Long proyectoId) {
		super("El usuario " + usuarioId + " ya es miembro del proyecto " + proyectoId);
	}
}
