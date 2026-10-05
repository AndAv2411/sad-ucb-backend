package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.ColumnaFiltrable;
import bo.edu.ucb.saducb.modules.muestreo.dto.CondicionFiltro;
import bo.edu.ucb.saducb.modules.muestreo.dto.ModoFiltroPoblacion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Qué columnas de la población se pueden ordenar y filtrar, y cómo se leen los filtros que llegan en la petición
 * (2026-10-02, B6 del Dr. Mendoza). Sin Spring ni base de datos: valida y traduce a {@link ColumnaFiltrable} y
 * {@link CondicionFiltro}, que {@code PoblacionConsulta} convierte en SQL.
 *
 * <p>Las claves son las mismas que usa el frontend: {@code posicion} (el n.º de registro), las cuatro de siempre
 * —{@code numero}, {@code codigo}, {@code cliente}, {@code saldo}, columnas reales de la tabla— y {@code c0},
 * {@code c1}… para las columnas del Excel (V42), que viven en el JSONB {@code datos}.
 */
public final class FiltrosDePoblacion {

	/** Más que esto no lo arma nadie a mano, y acota el SQL que se genera. */
	public static final int MAX_FILTROS = 10;

	/** Lo que entra en un código o una descripción, con margen. */
	public static final int MAX_VALOR = 100;

	private static final Pattern COLUMNA_DEL_EXCEL = Pattern.compile("c(\\d{1,3})");

	private FiltrosDePoblacion() {
	}

	/**
	 * La columna de esa clave en esta población. {@code campo} es el parámetro que la trajo, para el mensaje de error.
	 * Una columna del Excel es numérica si así quedó al importarla (V45); sin ese dato, de texto, que no falla nunca.
	 */
	public static ColumnaFiltrable columna(
			String clave, List<String> columnasDelExcel, List<Boolean> numericas, String campo) {
		String c = clave == null ? "" : clave.strip();
		switch (c) {
			case "posicion":
				return new ColumnaFiltrable(c, "N° de registro", "p.posicion", null, true);
			case "numero":
				return new ColumnaFiltrable(c, "N°", "p.numero_fila", null, true);
			case "codigo":
				return new ColumnaFiltrable(c, "Código", "p.codigo", null, false);
			case "cliente":
				return new ColumnaFiltrable(c, "Cliente", "p.cliente", null, false);
			case "saldo":
				return new ColumnaFiltrable(c, "Saldo", "p.saldo", null, true);
			default:
				Matcher m = COLUMNA_DEL_EXCEL.matcher(c);
				if (m.matches() && columnasDelExcel != null) {
					int i = Integer.parseInt(m.group(1));
					if (i < columnasDelExcel.size()) {
						boolean numerica = numericas != null && i < numericas.size() && Boolean.TRUE.equals(numericas.get(i));
						return new ColumnaFiltrable(c, columnasDelExcel.get(i), null, i, numerica);
					}
				}
				throw new CampoInvalidoException(campo, "No existe la columna «" + c + "» en esta población.");
		}
	}

	/**
	 * Lee los filtros, cada uno como {@code columna:modo:valor} —el valor puede tener dos puntos: se parte en las dos
	 * primeras—. Se combinan todos con Y: dos condiciones sobre la misma columna arman un rango.
	 */
	public static List<CondicionFiltro> leer(List<String> filtros, List<String> columnasDelExcel, List<Boolean> numericas) {
		if (filtros == null || filtros.isEmpty()) return List.of();
		if (filtros.size() > MAX_FILTROS) {
			throw new CampoInvalidoException("filtro", "Se pueden combinar hasta " + MAX_FILTROS + " filtros.");
		}
		List<CondicionFiltro> condiciones = new ArrayList<>();
		for (String f : filtros) {
			String[] partes = f == null ? new String[0] : f.split(":", 3);
			if (partes.length < 3) {
				throw new CampoInvalidoException("filtro", "Cada filtro va como columna:modo:valor.");
			}
			ColumnaFiltrable col = columna(partes[0], columnasDelExcel, numericas, "filtro");
			ModoFiltroPoblacion modo = modo(partes[1]);
			String valor = partes[2].strip();
			if (valor.isEmpty()) {
				throw new CampoInvalidoException("filtro", "Falta el valor del filtro de «" + col.titulo() + "».");
			}
			if (valor.length() > MAX_VALOR) {
				throw new CampoInvalidoException("filtro", "El valor de un filtro admite hasta " + MAX_VALOR + " caracteres.");
			}
			if (modo.esSoloNumerico() && !col.numerica()) {
				throw new CampoInvalidoException("filtro", "«" + col.titulo()
						+ "» no es una columna numérica: se filtra con contiene, empieza con, es igual o no contiene.");
			}
			boolean comparaNumeros = modo.esSoloNumerico() || (modo == ModoFiltroPoblacion.IGUAL && col.numerica());
			condiciones.add(comparaNumeros
					? new CondicionFiltro(col, modo, null, numero(valor))
					: new CondicionFiltro(col, modo, valor.toLowerCase(Locale.ROOT), null));
		}
		return condiciones;
	}

	private static ModoFiltroPoblacion modo(String texto) {
		try {
			return ModoFiltroPoblacion.valueOf(texto.strip().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new CampoInvalidoException("filtro", "No existe el modo de filtro «" + texto.strip() + "».");
		}
	}

	private static BigDecimal numero(String texto) {
		try {
			return new BigDecimal(texto);
		} catch (NumberFormatException e) {
			throw new CampoInvalidoException("filtro", "«" + texto + "» no es un número.");
		}
	}

	/**
	 * Cuáles columnas del Excel son numéricas, al importarlas: al menos un número y ningún otro valor (las celdas vacías
	 * no cuentan). La misma regla que la migración V45 aplica a las poblaciones ya importadas.
	 */
	public static List<Boolean> columnasNumericas(List<String> columnas, List<List<Object>> filas) {
		if (columnas == null) return null;
		List<Boolean> numericas = new ArrayList<>(columnas.size());
		for (int i = 0; i < columnas.size(); i++) {
			boolean hayNumero = false;
			boolean hayOtro = false;
			for (List<Object> datos : filas) {
				Object v = datos == null || i >= datos.size() ? null : datos.get(i);
				if (v instanceof Number) {
					hayNumero = true;
				} else if (v != null) {
					hayOtro = true;
					break;
				}
			}
			numericas.add(hayNumero && !hayOtro);
		}
		return numericas;
	}
}
