package bo.edu.ucb.saducb.common.exception;

public class EvidenciaNoEncontradaException extends RuntimeException {

	public EvidenciaNoEncontradaException(Long id) {
		super("No existe una evidencia con id: " + id);
	}
}
