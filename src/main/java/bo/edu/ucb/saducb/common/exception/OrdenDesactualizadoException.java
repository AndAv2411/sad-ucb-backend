package bo.edu.ucb.saducb.common.exception;

/**
 * Un reordenamiento del cuestionario de la 3.1 que no coincide con lo que el ciclo tiene ahora (V61): alguien agregó,
 * borró o movió algo mientras tanto, o el pedido trae una pregunta o una sección ajena. No se guarda nada.
 */
public class OrdenDesactualizadoException extends RuntimeException {

	public OrdenDesactualizadoException() {
		super("El cuestionario cambió mientras lo ordenabas: vuelve a cargarlo y ordénalo de nuevo.");
	}
}
