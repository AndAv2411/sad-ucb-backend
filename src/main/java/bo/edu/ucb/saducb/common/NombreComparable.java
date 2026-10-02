package bo.edu.ucb.saducb.common;

import java.text.Normalizer;
import java.util.Locale;

/**
 * La forma de un nombre para compararlo con otro, sin que importen mayúsculas, tildes ni espacios de más (pedido del
 * autor, 2026-10-01): «Compras», «compras » y «Cómpras» son el mismo ciclo. La ñ cuenta como n, igual que la tilde:
 * dos ciclos que solo se diferencian en eso serían igual de confusos en una lista.
 */
public final class NombreComparable {

	private NombreComparable() {}

	public static String de(String nombre) {
		if (nombre == null) {
			return "";
		}
		String sinMarcas = Normalizer.normalize(nombre, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		return sinMarcas.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
	}

	/** El nombre tal como se guarda: sin espacios en los bordes ni repetidos. Mayúsculas y tildes se respetan. */
	public static String limpio(String nombre) {
		return nombre == null ? null : nombre.replaceAll("\\s+", " ").strip();
	}
}
