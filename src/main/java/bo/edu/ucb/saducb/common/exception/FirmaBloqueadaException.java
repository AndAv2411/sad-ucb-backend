package bo.edu.ucb.saducb.common.exception;

/**
 * Una firma de la sub-fase que el estado de su contenido no permite todavía (V48: las preguntas de la 3.1). A diferencia
 * de {@link TransicionInvalidaException}, el estado de la sub-fase sí la admite: lo que falta es resolver algo adentro, y
 * el mensaje dice qué.
 */
public class FirmaBloqueadaException extends RuntimeException {

	public FirmaBloqueadaException(String mensaje) {
		super(mensaje);
	}
}
