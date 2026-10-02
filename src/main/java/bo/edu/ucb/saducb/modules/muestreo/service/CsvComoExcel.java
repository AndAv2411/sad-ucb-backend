package bo.edu.ucb.saducb.modules.muestreo.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Un CSV de población, convertido a un libro de Excel en memoria (2026-10-01). Muchos sistemas contables exportan CSV,
 * y antes había que abrirlo en Excel y guardarlo como .xlsx. Convertido al entrar, todo lo demás —vista previa, mapeo,
 * filas de total, montos, observaciones— funciona igual que con un Excel.
 *
 * <ul>
 *   <li><b>Separador</b>: punto y coma, coma o tabulación, el que aparezca de forma más pareja en las primeras líneas
 *       (en Bolivia, con coma decimal, lo habitual es el punto y coma).
 *   <li><b>Codificación</b>: UTF-8 si el archivo lo es (con o sin BOM); si no, Windows-1252, la de los sistemas que
 *       exportan desde Excel en español. Sin esto las tildes llegaban rotas.
 *   <li><b>Comillas</b> como en RFC 4180: un campo entre comillas puede tener separadores, saltos de línea y comillas
 *       dobladas.
 *   <li><b>Números</b>: un campo que es claramente un monto o una cantidad se guarda como número, para que se pueda
 *       sumar; un código con ceros adelante («00123»), uno muy largo o cualquier otra cosa queda como texto.
 * </ul>
 */
public final class CsvComoExcel {

	private static final char[] SEPARADORES = {';', ',', '\t'};
	private static final int LINEAS_PARA_DETECTAR = 20;
	private static final Pattern NUMERICO = Pattern.compile("[\\s(+\\-$a-zA-Z.]*\\d[\\d.,\\s]*[)a-zA-Z$]*\\s*");

	private CsvComoExcel() {
	}

	/** Si el contenido parece texto (un CSV), y no un binario cualquiera. */
	public static boolean pareceTexto(byte[] contenido) {
		int limite = Math.min(contenido.length, 4096);
		for (int i = 0; i < limite; i++) {
			if (contenido[i] == 0) {
				return false;
			}
		}
		return contenido.length > 0;
	}

	/** El CSV como .xlsx, con una sola hoja llamada «CSV». */
	public static byte[] convertir(byte[] contenido) {
		String texto = decodificar(contenido);
		char separador = detectarSeparador(texto);
		List<List<String>> filas = leer(texto, separador);
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Sheet hoja = libro.createSheet("CSV");
			for (int i = 0; i < filas.size(); i++) {
				Row row = hoja.createRow(i);
				List<String> campos = filas.get(i);
				for (int c = 0; c < campos.size(); c++) {
					String campo = campos.get(c);
					if (campo.isEmpty()) {
						continue;
					}
					BigDecimal numero = comoNumero(campo);
					if (numero != null) {
						row.createCell(c).setCellValue(numero.doubleValue());
					} else {
						row.createCell(c).setCellValue(campo);
					}
				}
			}
			libro.write(salida);
			return salida.toByteArray();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	static String decodificar(byte[] contenido) {
		int desde = contenido.length >= 3 && (contenido[0] & 0xFF) == 0xEF && (contenido[1] & 0xFF) == 0xBB
				&& (contenido[2] & 0xFF) == 0xBF ? 3 : 0;
		ByteBuffer bytes = ByteBuffer.wrap(contenido, desde, contenido.length - desde);
		try {
			return StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(bytes)
					.toString();
		} catch (CharacterCodingException ex) {
			return new String(contenido, desde, contenido.length - desde, Charset.forName("windows-1252"));
		}
	}

	/**
	 * El separador que aparece más veces y de forma más pareja en las primeras líneas no vacías (fuera de comillas). Sin
	 * ninguno, el punto y coma: un CSV de una sola columna se lee igual.
	 */
	static char detectarSeparador(String texto) {
		List<String> lineas = texto.lines().filter(l -> !l.isBlank()).limit(LINEAS_PARA_DETECTAR).toList();
		char mejor = ';';
		double mejorPuntaje = 0;
		for (char s : SEPARADORES) {
			int total = 0;
			int lineasConEl = 0;
			for (String linea : lineas) {
				int n = contarFueraDeComillas(linea, s);
				total += n;
				if (n > 0) {
					lineasConEl++;
				}
			}
			// Las que aparecen en casi todas las líneas pesan más que las que se amontonan en una sola.
			double puntaje = lineas.isEmpty() ? 0 : total * ((double) lineasConEl / lineas.size());
			if (puntaje > mejorPuntaje) {
				mejorPuntaje = puntaje;
				mejor = s;
			}
		}
		return mejor;
	}

	private static int contarFueraDeComillas(String linea, char separador) {
		int n = 0;
		boolean enComillas = false;
		for (char ch : linea.toCharArray()) {
			if (ch == '"') {
				enComillas = !enComillas;
			} else if (ch == separador && !enComillas) {
				n++;
			}
		}
		return n;
	}

	/** RFC 4180, tolerante: comillas dobladas dentro de un campo entre comillas, saltos de línea dentro de comillas. */
	static List<List<String>> leer(String texto, char separador) {
		List<List<String>> filas = new ArrayList<>();
		List<String> fila = new ArrayList<>();
		StringBuilder campo = new StringBuilder();
		boolean enComillas = false;
		for (int i = 0; i < texto.length(); i++) {
			char ch = texto.charAt(i);
			if (enComillas) {
				if (ch == '"') {
					if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
						campo.append('"');
						i++;
					} else {
						enComillas = false;
					}
				} else {
					campo.append(ch);
				}
			} else if (ch == '"') {
				enComillas = true;
			} else if (ch == separador) {
				fila.add(campo.toString().strip());
				campo.setLength(0);
			} else if (ch == '\n' || ch == '\r') {
				if (ch == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
					i++;
				}
				fila.add(campo.toString().strip());
				campo.setLength(0);
				filas.add(fila);
				fila = new ArrayList<>();
			} else {
				campo.append(ch);
			}
		}
		if (campo.length() > 0 || !fila.isEmpty()) {
			fila.add(campo.toString().strip());
			filas.add(fila);
		}
		return filas;
	}

	/**
	 * El número, si el campo es claramente uno: un monto o una cantidad, con su moneda y su signo. Queda como texto lo
	 * que empieza con cero sin ser «0» o «0,xx» (un código), lo que tiene más de 15 cifras (Excel no lo guardaría
	 * exacto) y todo lo que no se puede leer como monto.
	 */
	static BigDecimal comoNumero(String campo) {
		String s = campo.strip();
		if (!NUMERICO.matcher(s).matches()) {
			return null;
		}
		String cifras = s.replaceAll("[^0-9]", "");
		if (cifras.isEmpty() || cifras.length() > 15) {
			return null;
		}
		String sinSigno = s.replaceAll("^[\\s(+\\-]+", "");
		if (sinSigno.length() > 1 && sinSigno.charAt(0) == '0' && Character.isDigit(sinSigno.charAt(1))) {
			return null; // 00123: un código
		}
		if (!agrupacionValida(s.replaceAll("[^0-9.,]", ""))) {
			return null; // 1.1.01: un código de cuenta, no un número con miles
		}
		return MontoExcel.interpretar(s);
	}

	/**
	 * Que los separadores tengan sentido de número: el de miles separa grupos de exactamente tres cifras, y el decimal
	 * aparece una sola vez al final. «1.234.567,89» sí; «1.1.01» o «12.34.5» no.
	 */
	static boolean agrupacionValida(String nucleo) {
		int punto = nucleo.lastIndexOf('.');
		int coma = nucleo.lastIndexOf(',');
		if (punto < 0 && coma < 0) {
			return true;
		}
		String enteros;
		char miles;
		if (punto >= 0 && coma >= 0) {
			int decimal = Math.max(punto, coma);
			miles = decimal == punto ? ',' : '.';
			if (nucleo.indexOf(nucleo.charAt(decimal)) != decimal) {
				return false; // el decimal, repetido
			}
			enteros = nucleo.substring(0, decimal);
		} else {
			char separador = punto >= 0 ? '.' : ',';
			long veces = nucleo.chars().filter(c -> c == separador).count();
			int digitosDespues = nucleo.length() - nucleo.lastIndexOf(separador) - 1;
			if (veces == 1 && digitosDespues != 3) {
				return true; // 12,5 o 1.75: decimal
			}
			miles = separador;
			enteros = nucleo;
		}
		String[] grupos = enteros.split(Pattern.quote(String.valueOf(miles)), -1);
		if (grupos[0].isEmpty() || grupos[0].length() > 3 && grupos.length > 1) {
			return false;
		}
		for (int i = 1; i < grupos.length; i++) {
			if (grupos[i].length() != 3) {
				return false;
			}
		}
		return true;
	}
}
