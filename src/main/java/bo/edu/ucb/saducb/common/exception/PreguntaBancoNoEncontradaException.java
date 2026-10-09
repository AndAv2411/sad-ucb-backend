package bo.edu.ucb.saducb.common.exception;

/** La pregunta del banco de control interno no existe (o la borró otro administrador). */
public class PreguntaBancoNoEncontradaException extends RuntimeException {

	public PreguntaBancoNoEncontradaException(Long id) {
		super("No existe la pregunta " + id + " del banco.");
	}
}
