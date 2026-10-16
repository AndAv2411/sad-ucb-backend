package bo.edu.ucb.saducb.common.exception;

/** Crear una cuenta propia con un correo que no es de un dominio admitido (sad-ucb.registro.dominios-permitidos) (400). */
public class CorreoNoAdmitidoException extends RuntimeException {

	public CorreoNoAdmitidoException(String dominios) {
		super("Para crear una cuenta usa tu correo institucional (" + dominios + ").");
	}
}
