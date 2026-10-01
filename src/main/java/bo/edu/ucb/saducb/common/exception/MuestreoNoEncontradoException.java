package bo.edu.ucb.saducb.common.exception;

public class MuestreoNoEncontradoException extends RuntimeException {

	public MuestreoNoEncontradoException(Long muestreoId) {
		super("No existe el muestreo con id: " + muestreoId);
	}
}
