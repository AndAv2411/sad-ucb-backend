package bo.edu.ucb.saducb.common.exception;

/**
 * Borrar un ciclo con preguntas del cuestionario cuando la 3.1 ya está revisada o aprobada (V48): las preguntas se
 * borrarían en cascada y cambiaría lo que se revisó. Se puede pedir desde la 3.2, así que el mensaje nombra la 3.1.
 */
public class CicloConPreguntasException extends RuntimeException {

	public CicloConPreguntasException(String ciclo, String estado31) {
		super("El ciclo «" + ciclo + "» tiene preguntas del cuestionario en la 3.1, que está " + estado31
				+ ": no se puede eliminar.");
	}
}
