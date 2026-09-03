package bo.edu.ucb.saducb.common.exception;

public class UsuarioNoEncontradoPorEmailException extends RuntimeException {

	public UsuarioNoEncontradoPorEmailException(String email) {
		super("No existe una cuenta con el correo: " + email);
	}
}
