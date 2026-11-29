package bo.edu.ucb.saducb.common.exception;

/**
 * Borrar o renombrar un ciclo que usa una sub-fase revisada o aprobada (revisión del 2026-11-29, #4): cambiaría lo que
 * alguien ya revisó. Mismo 409 «Ciclo en uso» que {@link CicloConPreguntasException}, que es su caso particular en la 3.1.
 */
public class CicloEnUsoException extends RuntimeException {

	public CicloEnUsoException(String ciclo, String codigo, String estado, boolean renombrar) {
		super("El ciclo «" + ciclo + "» se usa en la " + codigo + ", que está " + estado + ": no se puede "
				+ (renombrar ? "renombrar (la descripción sí se puede cambiar)." : "eliminar."));
	}
}
