package bo.edu.ucb.saducb.common.exception;

import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;

public class TransicionInvalidaException extends RuntimeException {

	public TransicionInvalidaException(EstadoFase estadoActual, String accionIntentada) {
		super("No se puede " + accionIntentada + " una fase en estado " + etiqueta(estadoActual));
	}

	private static String etiqueta(EstadoFase estado) {
		return estado == null ? "Por iniciar" : estado.name();
	}
}
