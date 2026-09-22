package bo.edu.ucb.saducb.modules.alcance.service;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Los objetivos específicos de 2.1 como lista (2026-09-22).
 *
 * <p>Se guardan en un solo {@code TEXT} ({@code alcance_objetivo.objetivos_especificos}), **un objetivo por línea**:
 * el formulario los edita como lista y los une con saltos de línea. No hay tabla propia porque ninguna otra parte del
 * sistema consulta un objetivo por separado; si algún día hiciera falta (por ejemplo, enlazar cada objetivo con un
 * riesgo), partir este texto sería la migración.
 *
 * <p>Los datos anteriores a la lista se escribieron a mano, a veces numerados ("1. Verificar…"). Por eso al partir se
 * quita la numeración o viñeta del comienzo, **solo si la sigue un espacio**: así "1.5 % de materialidad" conserva su
 * número. La misma regla está en {@code src/lib/objetivos.ts} del frontend, con los mismos casos en sus tests.
 */
public final class ObjetivosEspecificos {

	private static final Pattern MARCA_INICIAL = Pattern.compile("^(?:\\d{1,3}[.)\\-]|[-•*·–])\\s+");

	private ObjetivosEspecificos() {}

	/** Un objetivo por línea no vacía, sin la numeración que se haya escrito a mano. {@code null} da lista vacía. */
	public static List<String> partir(String texto) {
		if (texto == null) {
			return List.of();
		}
		return Arrays.stream(texto.split("\\R"))
				.map(String::strip)
				.map(linea -> MARCA_INICIAL.matcher(linea).replaceFirst("").strip())
				.filter(linea -> !linea.isEmpty())
				.toList();
	}
}
