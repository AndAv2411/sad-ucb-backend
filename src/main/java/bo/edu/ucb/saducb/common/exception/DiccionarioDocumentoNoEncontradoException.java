package bo.edu.ucb.saducb.common.exception;

public class DiccionarioDocumentoNoEncontradoException extends RuntimeException {

	public DiccionarioDocumentoNoEncontradoException(Long id) {
		super("No existe un documento del diccionario con id: " + id);
	}
}
