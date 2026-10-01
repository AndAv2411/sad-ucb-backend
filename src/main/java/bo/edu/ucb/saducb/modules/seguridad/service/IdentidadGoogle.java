package bo.edu.ucb.saducb.modules.seguridad.service;

import java.time.Instant;

/**
 * Lo que dice un ID token de Google ya verificado.
 *
 * @param sub identificador estable de la cuenta de Google; es por lo que se reconoce la cuenta, no por el email
 * @param email ya normalizado
 * @param nombre el nombre del perfil de Google; puede venir vacío
 * @param dominio el claim {@code hd}: el dominio de Google Workspace de la cuenta, o {@code null} si es personal
 * @param emitidoEn el {@code iat} del token
 */
public record IdentidadGoogle(String sub, String email, String nombre, String dominio, Instant emitidoEn) {

	/**
	 * Si Google es el dueño de este correo, y no solo lo verificó una vez.
	 *
	 * <p>Una cuenta de Google se puede crear con un correo de otro proveedor (ana@hotmail.com): Google lo verifica al
	 * crearla, pero no lo controla, y ese correo puede haber cambiado de manos después. Solo en Gmail y en Google
	 * Workspace (que trae {@code hd}) el correo es de Google, y solo ahí es seguro vincular sin más una cuenta de
	 * SAD-UCB que ya existía con ese email. Es el criterio que Google recomienda.
	 */
	public boolean correoAutoritativo() {
		return dominio != null || email.endsWith("@gmail.com") || email.endsWith("@googlemail.com");
	}
}
