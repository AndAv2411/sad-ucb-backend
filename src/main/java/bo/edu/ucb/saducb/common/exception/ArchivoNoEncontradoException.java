package bo.edu.ucb.saducb.common.exception;

public class ArchivoNoEncontradoException extends RuntimeException {

	public ArchivoNoEncontradoException(String rutaObjeto) {
		super("No se encontró el archivo en el storage: " + rutaObjeto);
	}
}
