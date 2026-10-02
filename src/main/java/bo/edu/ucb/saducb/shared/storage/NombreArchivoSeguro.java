package bo.edu.ucb.saducb.shared.storage;

/**
 * El nombre de un archivo subido, limpio para usarlo como parte de una ruta de almacenamiento (2026-10-01).
 *
 * <p>El nombre lo manda el navegador y es texto libre: un {@code ../../x.pdf} armado a mano se guardaba tal cual y,
 * como la ruta del objeto se compone con él, el archivo terminaba fuera de su carpeta (path traversal). Acá se queda
 * solo el último segmento —lo que hay después de la última barra, de cualquiera de las dos—, sin caracteres de
 * control, y recortado a {@value #MAXIMO} caracteres conservando la extensión: la columna es {@code VARCHAR(255)} y el
 * nombre en disco lleva además un UUID delante, y los sistemas de archivos no admiten nombres de más de 255.
 */
public final class NombreArchivoSeguro {

	static final int MAXIMO = 200;
	private static final int MAX_EXTENSION = 10;

	private NombreArchivoSeguro() {
	}

	public static String limpiar(String original) {
		String s = original == null ? "" : original;
		int corte = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
		s = s.substring(corte + 1).replaceAll("\\p{Cntrl}", "").strip();
		// "." o ".." no son nombres: quedarían como un segmento de ruta.
		if (s.isEmpty() || s.chars().allMatch(c -> c == '.')) {
			return "archivo";
		}
		if (s.length() <= MAXIMO) {
			return s;
		}
		int punto = s.lastIndexOf('.');
		String extension = punto > 0 && s.length() - punto <= MAX_EXTENSION ? s.substring(punto) : "";
		return s.substring(0, MAXIMO - extension.length()) + extension;
	}
}
