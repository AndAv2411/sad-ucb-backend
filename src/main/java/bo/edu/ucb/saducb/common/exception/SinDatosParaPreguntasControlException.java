package bo.edu.ucb.saducb.common.exception;

/**
 * Se pidieron preguntas de control interno a la IA sin perfil de la entidad (1.1 y 1.2 vacías) y sin el entendimiento
 * del ciclo (3.2). Sin nada del proyecto, las preguntas serían de manual y no de esta entidad: mejor decir qué falta
 * (V74, 2026-11-30).
 */
public class SinDatosParaPreguntasControlException extends RuntimeException {

	public SinDatosParaPreguntasControlException() {
		super("La IA todavía no tiene datos del proyecto para sugerir preguntas. Describe primero a la entidad en 1.1 o "
				+ "1.2, o cómo funciona el ciclo en 3.2.");
	}
}
