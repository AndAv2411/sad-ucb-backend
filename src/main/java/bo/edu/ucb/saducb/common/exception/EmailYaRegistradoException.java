package bo.edu.ucb.saducb.common.exception;

public class EmailYaRegistradoException extends RuntimeException {

	public EmailYaRegistradoException(String email) {
		super("Ya existe un usuario registrado con el email: " + email);
	}
}
