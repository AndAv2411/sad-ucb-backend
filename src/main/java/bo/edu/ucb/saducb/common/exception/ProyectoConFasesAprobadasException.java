package bo.edu.ucb.saducb.common.exception;

public class ProyectoConFasesAprobadasException extends RuntimeException {

	public ProyectoConFasesAprobadasException(Long proyectoId) {
		super("El proyecto " + proyectoId + " tiene al menos una fase APROBADO — es trabajo terminado y "
				+ "calificado, no se puede borrar. Si se creó por error o es de prueba y ninguna fase llegó a "
				+ "aprobarse, sí se puede borrar.");
	}
}
