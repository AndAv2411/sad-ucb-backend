package bo.edu.ucb.saducb.common.exception;

/** El correo de la cuenta de Google no es de un dominio admitido (sad-ucb.google.dominios-permitidos) (403). */
public class DominioNoPermitidoException extends RuntimeException {

	public DominioNoPermitidoException(String email) {
		super("Las cuentas de " + email.substring(email.lastIndexOf('@') + 1) + " no pueden entrar a este sistema.");
	}
}
