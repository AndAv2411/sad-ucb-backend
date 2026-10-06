package bo.edu.ucb.saducb.common.exception;

public class PreguntaNoEncontradaException extends RuntimeException {

	public PreguntaNoEncontradaException(Long id) {
		super("No existe una pregunta de cuestionario con id: " + id);
	}
}
