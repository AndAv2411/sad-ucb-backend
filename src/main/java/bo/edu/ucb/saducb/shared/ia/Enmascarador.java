package bo.edu.ucb.saducb.shared.ia;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Enmascarado reversible de datos sensibles antes de consultar a la IA (caso de uso "Enmascarar datos sensibles",
 * RNF-07). Cada valor sensible se reemplaza por un marcador estable —{@code ENTIDAD_01}, {@code PERSONA_002}— y,
 * al volver la respuesta, los marcadores se reemplazan por los valores reales.
 *
 * <p>Se hace acá y no en el servicio de IA porque este backend es el dueño del modelo de datos: sabe qué columnas
 * son nombres (la razón social, los competidores, el equipo) porque son campos tipados, no texto libre. La tabla
 * de correspondencias vive solo en esta instancia, que dura una petición: nunca se guarda en ninguna parte.
 *
 * <p>Lo que <b>no</b> puede hacer: reconocer un nombre que aparezca en un texto libre sin estar registrado en un
 * campo (un cliente mencionado en "principales clientes", por ejemplo). Eso requeriría reconocimiento de
 * entidades, y un falso negativo ahí sería silencioso; se prefirió enmascarar con certeza lo que el sistema sabe
 * que es un nombre, y decirlo.
 */
public final class Enmascarador {

	/** Sufijos societarios: "Embotelladora BEBA S.A." también aparece escrita "Embotelladora BEBA". */
	private static final Pattern SUFIJO_SOCIETARIO = Pattern.compile(
			"[\\s,]+(S\\.?\\s?A\\.?(\\s?M\\.?)?|S\\.?\\s?R\\.?\\s?L\\.?|LTDA\\.?|S\\.?\\s?C\\.?|INC\\.?|CORP\\.?)$",
			Pattern.CASE_INSENSITIVE);

	/** Menos de esto no se enmascara: "SA" o "Luz" reemplazados en todo el texto romperían palabras comunes. */
	private static final int LARGO_MINIMO = 4;

	private final Map<String, String> marcadorPorValor = new LinkedHashMap<>();
	private final Map<String, String> valorPorMarcador = new HashMap<>();
	private final Map<String, Integer> contadorPorPrefijo = new HashMap<>();
	private Pattern patronValores;

	/**
	 * Registra un valor sensible y devuelve su marcador; si ya estaba registrado, el mismo de antes. Un valor vacío
	 * o demasiado corto no se registra y devuelve null.
	 */
	public String registrar(String valor, String prefijo) {
		String limpio = limpiar(valor);
		if (limpio.length() < LARGO_MINIMO) {
			return null;
		}
		String existente = marcadorPorValor.get(clave(limpio));
		if (existente != null) {
			return existente;
		}
		int numero = contadorPorPrefijo.merge(prefijo, 1, Integer::sum);
		String marcador = "%s_%02d".formatted(prefijo, numero);
		marcadorPorValor.put(clave(limpio), marcador);
		valorPorMarcador.put(marcador, limpio);
		patronValores = null;
		return marcador;
	}

	/**
	 * Una razón social: se registra entera y también sin el sufijo societario, con el mismo marcador, porque en los
	 * textos del estudiante aparece de las dos formas.
	 */
	public String registrarRazonSocial(String razonSocial, String prefijo) {
		String marcador = registrar(razonSocial, prefijo);
		if (marcador != null) {
			String nucleo = SUFIJO_SOCIETARIO.matcher(limpiar(razonSocial)).replaceFirst("");
			if (nucleo.length() >= LARGO_MINIMO && !marcadorPorValor.containsKey(clave(nucleo))) {
				marcadorPorValor.put(clave(nucleo), marcador);
				patronValores = null;
			}
		}
		return marcador;
	}

	/** El texto con cada valor registrado reemplazado por su marcador. Sin distinguir mayúsculas. */
	public String enmascarar(String texto) {
		if (texto == null || texto.isEmpty() || marcadorPorValor.isEmpty()) {
			return texto;
		}
		Matcher m = patron().matcher(texto);
		StringBuilder salida = new StringBuilder();
		while (m.find()) {
			m.appendReplacement(salida, Matcher.quoteReplacement(marcadorPorValor.get(clave(m.group()))));
		}
		m.appendTail(salida);
		return salida.toString();
	}

	/** El texto con cada marcador conocido reemplazado por el valor real. Un marcador que la IA inventó queda igual. */
	public String restituir(String texto) {
		if (texto == null || texto.isEmpty() || valorPorMarcador.isEmpty()) {
			return texto;
		}
		Matcher m = Pattern.compile("\\b[A-Z]+_\\d{2,}\\b").matcher(texto);
		StringBuilder salida = new StringBuilder();
		while (m.find()) {
			String real = valorPorMarcador.get(m.group());
			m.appendReplacement(salida, Matcher.quoteReplacement(real != null ? real : m.group()));
		}
		m.appendTail(salida);
		return salida.toString();
	}

	public int cantidadDeValores() {
		return valorPorMarcador.size();
	}

	private Pattern patron() {
		if (patronValores == null) {
			// Los más largos primero: "Embotelladora BEBA S.A." antes que "Embotelladora BEBA", para que el más
			// específico gane y no quede un " S.A." suelto después del marcador.
			List<String> valores = new ArrayList<>(marcadorPorValor.keySet());
			valores.sort(Comparator.comparingInt(String::length).reversed());
			String alternativas = valores.stream()
					.map(v -> Pattern.quote(v).replace(" ", "\\E\\s+\\Q"))
					.collect(Collectors.joining("|"));
			// Bordes de palabra "a mano": \b no conoce las letras con tilde, y "Ñandú S.A." termina en un punto.
			patronValores = Pattern.compile(
					"(?<![\\p{L}\\p{N}])(?:" + alternativas + ")(?![\\p{L}\\p{N}])",
					Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		}
		return patronValores;
	}

	private static String limpiar(String valor) {
		return valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
	}

	private static String clave(String valor) {
		return limpiar(valor).toLowerCase(Locale.ROOT);
	}
}
