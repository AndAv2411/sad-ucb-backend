package bo.edu.ucb.saducb.common.exception;

/** El proyecto ya usó todas sus consultas a la IA (ver {@code LimiteConsultasIa}). */
public class LimiteConsultasIaException extends RuntimeException {

	public LimiteConsultasIaException(int limite) {
		super("Este proyecto ya usó sus " + limite + " consultas a la IA.");
	}
}
