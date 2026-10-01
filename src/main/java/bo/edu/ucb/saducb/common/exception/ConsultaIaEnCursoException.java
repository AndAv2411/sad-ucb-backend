package bo.edu.ucb.saducb.common.exception;

/** Ya hay una consulta a la IA en curso para esa sub-fase (ver {@code ConsultasIaEnCurso}). */
public class ConsultaIaEnCursoException extends RuntimeException {

	public ConsultaIaEnCursoException() {
		super("Ya hay una consulta a la IA en curso para esta sub-fase. Espera a que termine —puede tardar un par "
				+ "de minutos— y vuelve a abrir las sugerencias.");
	}
}
