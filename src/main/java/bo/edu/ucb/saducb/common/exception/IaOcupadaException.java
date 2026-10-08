package bo.edu.ucb.saducb.common.exception;

/** La IA ya está atendiendo otra consulta, de otra sub-fase (ver {@code ConsultasIaEnCurso}). */
public class IaOcupadaException extends RuntimeException {

	public IaOcupadaException() {
		super("La IA está atendiendo otra consulta. Intenta de nuevo en un momento.");
	}
}
