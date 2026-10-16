package bo.edu.ucb.saducb.common.exception;

/**
 * Editar o borrar un hallazgo rechazado (V64, P5 de la presentación del 2026-10-13): queda como registro de qué se
 * propuso y por qué no se aceptó. Un revisor puede aceptarlo; si hay que corregirlo, se registra otro.
 */
public class HallazgoRechazadoException extends RuntimeException {

	public HallazgoRechazadoException(String accion) {
		super("El hallazgo está rechazado y queda como registro: no se puede " + accion
				+ ". Si hay que corregirlo, registra uno nuevo.");
	}
}
