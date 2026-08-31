package bo.edu.ucb.saducb.common.exception;

public class CicloAuditoriaYaExisteException extends RuntimeException {

	public CicloAuditoriaYaExisteException(String nombre, Long proyectoId) {
		super("Ya existe un ciclo de auditoría con nombre '" + nombre + "' en el proyecto " + proyectoId);
	}
}
