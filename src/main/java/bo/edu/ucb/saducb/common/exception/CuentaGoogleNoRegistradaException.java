package bo.edu.ucb.saducb.common.exception;

import lombok.Getter;

/**
 * Alguien entró con Google y no hay cuenta de SAD-UCB para ese correo (404). No es un fallo: la respuesta lleva el correo
 * y el nombre de Google para que el frontend pregunte si crear la cuenta. Tampoco revela nada a quien no debe: para
 * llegar acá hay que tener un ID token de ese mismo correo.
 */
@Getter
public class CuentaGoogleNoRegistradaException extends RuntimeException {

	private final String email;
	private final String nombre;

	public CuentaGoogleNoRegistradaException(String email, String nombre) {
		super("No hay una cuenta de SAD-UCB para " + email + ".");
		this.email = email;
		this.nombre = nombre;
	}
}
