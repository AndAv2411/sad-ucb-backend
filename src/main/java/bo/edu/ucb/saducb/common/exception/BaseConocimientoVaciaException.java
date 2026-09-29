package bo.edu.ucb.saducb.common.exception;

/**
 * No hay ningún documento del diccionario incorporado a la IA. Sin normas, una sugerencia no tendría en qué
 * fundamentarse, y la tesis promete que la IA cita la norma que el estudiante puede abrir: mejor no sugerir nada
 * que sugerir sin respaldo.
 */
public class BaseConocimientoVaciaException extends RuntimeException {

	public BaseConocimientoVaciaException() {
		super("La IA todavía no tiene normas en su base de conocimientos. Un administrador tiene que incorporar al "
				+ "menos una NIA desde el diccionario.");
	}
}
