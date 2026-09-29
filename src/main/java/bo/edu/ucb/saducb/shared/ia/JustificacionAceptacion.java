package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;

/**
 * Por qué se aceptó una sugerencia de la IA (pedido del usuario, 2026-09-28). La misma regla para los riesgos de 4.3
 * y los procedimientos de 5.1:
 *
 * <ul>
 *   <li>Al <b>crear</b> con {@code sugeridoPorIa = true} es obligatoria: aceptar no es un clic, es un juicio escrito
 *       que el docente puede leer. Un elemento cargado a mano no la lleva (se ignora si viene).
 *   <li>Al <b>editar</b> un elemento de la IA, se puede corregir; si no viene ({@code null}), queda la que tenía.
 * </ul>
 *
 * <p>El mínimo de caracteres no es burocracia: sin él, "ok" o "sí" cumplirían la regla y no dirían nada.
 */
public final class JustificacionAceptacion {

	public static final String CAMPO = "justificacionAceptacion";
	public static final int MINIMO = 10;
	public static final int MAXIMO = 2000;

	private JustificacionAceptacion() {
	}

	/** La justificación limpia, o 400 nombrando el campo si falta o no alcanza. */
	public static String exigir(String valor) {
		String limpia = valor == null ? "" : valor.strip();
		if (limpia.length() < MINIMO) {
			throw new CampoInvalidoException(CAMPO,
					"explica por qué aceptas la sugerencia de la IA (al menos " + MINIMO + " caracteres)");
		}
		if (limpia.length() > MAXIMO) {
			throw new CampoInvalidoException(CAMPO, "máximo " + MAXIMO + " caracteres");
		}
		return limpia;
	}

	/** Al crear: exigida si viene de la IA, descartada si no. */
	public static String alCrear(boolean sugeridoPorIa, String valor) {
		return sugeridoPorIa ? exigir(valor) : null;
	}

	/** Al editar: solo un elemento de la IA la tiene; si no viene, queda la actual. */
	public static String alEditar(boolean sugeridoPorIa, String actual, String valor) {
		if (!sugeridoPorIa) {
			return null;
		}
		return valor == null ? actual : exigir(valor);
	}
}
