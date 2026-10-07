package bo.edu.ucb.saducb.common.exception;

/**
 * Una nota que no existe **o que no es de quien pregunta** (V49): las notas solo las ven quien las escribió y quien las
 * recibe, y responder 403 a los demás revelaría que existe.
 */
public class NotaNoEncontradaException extends RuntimeException {

	public NotaNoEncontradaException(Long id) {
		super("No existe una nota con id: " + id);
	}
}
