package bo.edu.ucb.saducb.common.exception;

/**
 * El registro existe en la base pero el archivo no está en el storage.
 *
 * El mensaje que llega al cliente es genérico a propósito: hasta el 2026-09-16 incluía la ruta interna del objeto
 * ({@code "No se encontró el archivo en el storage: ./data/evidencias/…"}), que le cuenta a quien la reciba dónde y
 * cómo se guardan los archivos. La ruta sigue disponible en {@link #getRutaObjeto()} para dejarla en el log del
 * servidor, que es donde sirve para diagnosticar.
 */
public class ArchivoNoEncontradoException extends RuntimeException {

	private final String rutaObjeto;

	public ArchivoNoEncontradoException(String rutaObjeto) {
		super("No se encontró el archivo solicitado.");
		this.rutaObjeto = rutaObjeto;
	}

	public String getRutaObjeto() {
		return rutaObjeto;
	}
}
