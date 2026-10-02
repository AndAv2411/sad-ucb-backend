package bo.edu.ucb.saducb.modules.muestreo.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Montos escritos **como texto** en un Excel de población (2026-09-22). Los que vienen como número en la celda no
 * pasan por acá: se leen tal cual.
 *
 * <p>Hasta esta fecha el texto se leía quitando las comas, o sea asumiendo formato estadounidense ({@code 1,234.56}).
 * Un saldo boliviano como {@code 2.181,61} quedaba en {@code 2.18161}: **2,18 en vez de 2.181,61, sin ningún error**.
 * Ahora se reconocen los dos formatos por el separador que aparece último, que es el decimal.
 *
 * <p>Negativos: un guion al principio o al final —de cualquier tipo: los Excel reales traen guiones tipográficos y
 * guiones blandos, como el {@code ‐ 2.181,61} de la planilla de BEBA— o el monto entre paréntesis, como se escribe en
 * contabilidad. Se quitan espacios, espacios duros y el símbolo de moneda.
 *
 * <p>Una ambigüedad resuelta a propósito: un único separador seguido de exactamente 3 dígitos ({@code 2.181},
 * {@code 2,181}) se toma como **separador de miles**. En saldos, que llevan 2 decimales, es lo que casi siempre
 * significa.
 */
public final class MontoExcel {

	private static final String GUIONES = "-­‐‑‒–—―−﹣－";
	// Monedas (2026-10-01): «Bs», «Bs.», «BOB», «$», «US$», «USD», «$us», delante o detrás. Antes un «US$» rechazaba
	// el archivo entero.
	private static final String SIMBOLOS = "us\\$|usd|\\$\\s?us|bob|bs\\.?|\\$";
	private static final Pattern MONEDA = Pattern.compile("(?i)^(" + SIMBOLOS + ")|(" + SIMBOLOS + ")$");
	private static final Pattern SOLO_CIFRAS = Pattern.compile("[0-9.,]+");

	private MontoExcel() {}

	/** El monto con 2 decimales, o {@code null} si el texto no es un monto (el llamador decide el error). */
	public static BigDecimal interpretar(String texto) {
		if (texto == null) {
			return null;
		}
		String s = texto.replace(' ', ' ').strip();
		// El cero contable: un guion solo (o varios, o uno tipográfico), sin cifras, como lo muestran los reportes.
		if (!s.isEmpty() && s.chars().allMatch(c -> GUIONES.indexOf(c) >= 0)) {
			return BigDecimal.ZERO.setScale(2);
		}
		boolean negativo = false;
		if (s.startsWith("(") && s.endsWith(")")) {
			negativo = true;
			s = s.substring(1, s.length() - 1).strip();
		}
		s = MONEDA.matcher(s).replaceAll("").strip();
		while (!s.isEmpty() && GUIONES.indexOf(s.charAt(0)) >= 0) {
			negativo = true;
			s = s.substring(1).strip();
		}
		while (!s.isEmpty() && GUIONES.indexOf(s.charAt(s.length() - 1)) >= 0) {
			negativo = true;
			s = s.substring(0, s.length() - 1).strip();
		}
		s = MONEDA.matcher(s).replaceAll("").replaceAll("\\s+", "");
		if (s.isEmpty() || !SOLO_CIFRAS.matcher(s).matches() || !Character.isDigit(s.charAt(s.length() - 1))) {
			return null;
		}

		String normalizado = normalizar(s);
		if (normalizado == null) {
			return null;
		}
		BigDecimal valor = new BigDecimal(normalizado).setScale(2, RoundingMode.HALF_UP);
		return negativo ? valor.negate() : valor;
	}

	/** Deja solo dígitos y, si hay decimales, un punto. {@code null} si los separadores no tienen sentido. */
	private static String normalizar(String s) {
		int ultimoPunto = s.lastIndexOf('.');
		int ultimaComa = s.lastIndexOf(',');
		char decimal;
		if (ultimoPunto >= 0 && ultimaComa >= 0) {
			decimal = ultimoPunto > ultimaComa ? '.' : ',';
		} else if (ultimoPunto >= 0 || ultimaComa >= 0) {
			char separador = ultimoPunto >= 0 ? '.' : ',';
			int veces = (int) s.chars().filter(c -> c == separador).count();
			int digitosDespues = s.length() - s.lastIndexOf(separador) - 1;
			// Repetido (1.234.567) o seguido de 3 dígitos (2.181): es de miles.
			decimal = (veces > 1 || digitosDespues == 3) ? 0 : separador;
		} else {
			return s;
		}
		char miles = decimal == '.' ? ',' : (decimal == ',' ? '.' : (ultimoPunto >= 0 ? '.' : ','));
		String sinMiles = s.replace(String.valueOf(miles), "");
		if (decimal == 0) {
			return sinMiles.isEmpty() ? null : sinMiles;
		}
		// Tras quitar los de miles, el decimal tiene que quedar uno solo.
		if (sinMiles.indexOf(decimal) != sinMiles.lastIndexOf(decimal)) {
			return null;
		}
		String resultado = sinMiles.replace(decimal, '.');
		return resultado.startsWith(".") ? "0" + resultado : resultado;
	}
}
