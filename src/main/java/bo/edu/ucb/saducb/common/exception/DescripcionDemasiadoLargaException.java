package bo.edu.ucb.saducb.common.exception;

/**
 * La descripción de un archivo supera el largo de su columna. Va aparte de {@link ArchivoInvalidoException}
 * porque el archivo en sí está bien: lo que falla es un campo, y se responde como el resto de los errores
 * de validación ({@code campo: mensaje}).
 */
public class DescripcionDemasiadoLargaException extends RuntimeException {

	public DescripcionDemasiadoLargaException(int maximo) {
		super("descripcion: el tamaño debe estar entre 0 y " + maximo);
	}
}
