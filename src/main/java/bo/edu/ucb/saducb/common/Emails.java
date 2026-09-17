package bo.edu.ucb.saducb.common;

import java.util.Locale;

/**
 * Forma canónica de un email en todo el sistema: sin espacios alrededor y en minúsculas.
 *
 * <p>Sin esto, «ana@ucb.edu.bo» y «Ana@ucb.edu.bo» eran dos cuentas distintas, el login fallaba si se escribía el
 * correo con otra capitalización que la del registro y una invitación respondía que el correo no tenía cuenta. Se
 * aplica al recibir cada petición (los DTO que traen un email lo normalizan en su constructor, antes de validarse)
 * y al asignarlo en {@code Usuario}; la migración V18 dejó en esta forma los emails existentes y agregó un índice
 * único sobre {@code lower(email)} para que la base tampoco admita variantes.
 *
 * <p>{@code Locale.ROOT} a propósito: con el locale del servidor, en turco «I» se volvería una «ı» sin punto.
 */
public final class Emails {

	private Emails() {
	}

	public static String normalizar(String email) {
		return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
	}
}
