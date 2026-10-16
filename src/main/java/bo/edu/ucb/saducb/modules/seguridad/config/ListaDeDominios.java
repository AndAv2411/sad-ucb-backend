package bo.edu.ucb.saducb.modules.seguridad.config;

import java.util.List;
import java.util.Locale;

/** Una lista de dominios de correo admitidos, como la escriben las propiedades (con espacios o vacíos de más). */
final class ListaDeDominios {

	private ListaDeDominios() {}

	static List<String> normalizados(List<String> dominios) {
		return dominios.stream()
				.map(d -> d.strip().toLowerCase(Locale.ROOT))
				.filter(d -> !d.isEmpty())
				.toList();
	}

	/** Sin dominios, cualquier correo. */
	static boolean admite(List<String> dominios, String email) {
		List<String> lista = normalizados(dominios);
		if (lista.isEmpty()) {
			return true;
		}
		String dominio = email.substring(email.lastIndexOf('@') + 1).strip().toLowerCase(Locale.ROOT);
		return lista.contains(dominio);
	}
}
