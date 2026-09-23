package bo.edu.ucb.saducb.common.exception;

/**
 * Una regla que cruza varios campos de la petición y que Bean Validation no puede expresar por campo (2026-09-22).
 * Se responde como el resto de los errores de validación, {@code campo: mensaje}, para que el frontend lo ponga
 * junto al campo.
 */
public class CampoInvalidoException extends RuntimeException {

	public CampoInvalidoException(String campo, String mensaje) {
		super(campo + ": " + mensaje);
	}
}
