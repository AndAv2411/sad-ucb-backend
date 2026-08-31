package bo.edu.ucb.saducb.common.exception;

public class CicloAuditoriaNoEncontradoException extends RuntimeException {

	public CicloAuditoriaNoEncontradoException(Long id) {
		super("No existe un ciclo de auditoría con id: " + id);
	}
}
