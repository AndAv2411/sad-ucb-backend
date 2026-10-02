package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * El resultado de un muestreo como papel de trabajo en Excel (pedido de auditoría, 2026-09-30).
 *
 * <p>Tres hojas:
 *
 * <ol>
 *   <li><b>Muestra</b>: los parámetros que reproducen el sorteo, las firmas de la sub-fase 4.2 y los registros —primero
 *       las partidas específicas, después los sorteados—, con el total.
 *   <li><b>Ficha de la prueba</b>: lo que el equipo escribió sobre la prueba (finalidad, cuenta, objetivo…).
 *   <li><b>Población</b>: todos los registros, en el orden en que se numeraron, con los que salieron marcados. Es lo que
 *       permite ver de dónde salió la muestra sin tener que cruzar dos archivos.
 * </ol>
 *
 * <p>Lo que importa del formato: los saldos van como <b>números</b> (con formato de miles y dos decimales), no como
 * texto, para que se puedan sumar y filtrar; los totales son fórmulas, con su valor ya calculado para los visores que
 * no recalculan; y la <b>semilla va como texto</b>, porque Excel guarda los números con 15 cifras y una semilla de 16
 * se redondearía: la anotada dejaría de reproducir la muestra.
 *
 * <p>Solo planificación: no hay columnas para el resultado de la prueba. Evaluar la muestra es ejecución y queda fuera
 * del alcance acordado.
 */
public final class ResultadoMuestreoExcel {

	/** Lo que el Excel dice del proyecto y de la sub-fase, además del muestreo. */
	public record Contexto(
			String proyecto,
			String entidad,
			String periodo,
			String simboloMoneda,
			String estadoSubfase,
			Firma elaborado,
			Firma revisado,
			Firma aprobado) {
	}

	/** Una firma de la sub-fase; {@code nombre} en {@code null} = pendiente. */
	public record Firma(String nombre, OffsetDateTime fecha) {
	}

	private static final ZoneId ZONA = ZoneId.of("America/La_Paz");
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
	private static final String FORMATO_MONTO = "#,##0.00";

	// La identidad visual de la U.C.B., la misma del borrador del MPA (MpaBorradorGenerator).
	private static final String AZUL = "005289";
	private static final String AZUL_CLARO = "E8F6FB";
	private static final String GRIS_TEXTO = "374656";
	private static final String GRIS_BORDE = "D3DCE5";

	/**
	 * Las columnas de datos de las dos tablas: las del Excel de la población, con sus nombres (V42), o las cuatro de
	 * siempre para una población importada antes. {@code importe} es la que se suma; -1 si no hay.
	 */
	private record Columnas(List<String> titulos, int[] anchos, int importe) {
	}

	private ResultadoMuestreoExcel() {
	}

	public static byte[] generar(
			Contexto contexto,
			Muestreo muestreo,
			List<MuestreoElemento> muestra,
			List<PoblacionElemento> poblacion,
			OffsetDateTime generadoEn) {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			Estilos estilos = new Estilos(libro);
			Columnas columnas = columnas(contexto, muestreo, poblacion);
			Map<Integer, PoblacionElemento> porPosicion = new HashMap<>();
			poblacion.forEach(p -> porPosicion.put(p.getPosicion(), p));
			hojaMuestra(libro, estilos, contexto, muestreo, muestra, poblacion.size(), generadoEn, columnas, porPosicion);
			hojaFicha(libro, estilos, muestreo);
			hojaPoblacion(libro, estilos, muestreo, muestra, poblacion, columnas);
			libro.getProperties().getCoreProperties().setTitle("Muestreo de auditoría — " + muestreo.getNombre());
			libro.getProperties().getCoreProperties().setCreator("SAD-UCB");
			libro.setActiveSheet(0);
			libro.write(salida);
			return salida.toByteArray();
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	// --- Hoja 1: la muestra -------------------------------------------------------------------------

	private static void hojaMuestra(
			XSSFWorkbook libro,
			Estilos e,
			Contexto c,
			Muestreo m,
			List<MuestreoElemento> muestra,
			int totalPoblacion,
			OffsetDateTime generadoEn,
			Columnas columnas,
			Map<Integer, PoblacionElemento> porPosicion) {
		XSSFSheet hoja = libro.createSheet("Muestra");
		// N°, Tipo y Reg., y después las columnas del Excel.
		int[] anchos = new int[3 + columnas.anchos().length];
		anchos[0] = 6;
		anchos[1] = 18;
		anchos[2] = 8;
		System.arraycopy(columnas.anchos(), 0, anchos, 3, columnas.anchos().length);
		anchos(hoja, anchos);
		// El encabezado ocupa al menos hasta la séptima columna: con pocas columnas de datos, el texto no tendría dónde ir.
		int ultimaColumna = Math.max(6, anchos.length - 1);
		int fila = 0;

		celda(hoja, fila, 0, "Muestreo de auditoría — " + m.getNombre(), e.titulo);
		fila++;
		celda(hoja, fila, 0, encabezadoProyecto(c), e.subtitulo);
		fila += 2;

		int desde = m.getRegistroDesde() == null ? 1 : m.getRegistroDesde();
		int hasta = m.getRegistroHasta() == null ? totalPoblacion : m.getRegistroHasta();
		long especificas = muestra.stream().filter(x -> x.getTipo() == TipoMuestreoElemento.PARTIDA_ESPECIFICA).count();
		long sorteados = muestra.size() - especificas;

		fila = dato(hoja, e, fila, ultimaColumna, "Población", poblacionDescrita(c, m, totalPoblacion));
		fila = dato(hoja, e, fila, ultimaColumna, "Método", "Muestreo aleatorio simple de registros, con semilla");
		fila = dato(hoja, e, fila, ultimaColumna, "Tamaño de la muestra", m.getTamanoMuestra() + " registros "
				+ (m.isPermitirDuplicados() ? "(con duplicados)" : "(sin duplicados)"));
		fila = dato(hoja, e, fila, ultimaColumna, "Semilla", m.getSemilla() == null ? "—" : m.getSemilla().toString());
		fila = dato(hoja, e, fila, ultimaColumna, "Rango sorteado", "Registros del " + desde + " al " + hasta);
		fila = dato(hoja, e, fila, ultimaColumna, "Sorteado el", fecha(m.getEjecutadoEn()));
		fila = dato(hoja, e, fila, ultimaColumna, "En la muestra",
				especificas + " partidas específicas (examinadas enteras, fuera del sorteo) y " + sorteados + " sorteados");
		fila = dato(hoja, e, fila, ultimaColumna, "Reproducción",
				"Con la misma población, las mismas partidas específicas y estos parámetros, el sistema vuelve a dar "
						+ "exactamente estos registros.");
		fila = dato(hoja, e, fila, ultimaColumna, "Sub-fase 4.2", c.estadoSubfase());
		fila = dato(hoja, e, fila, ultimaColumna, "Elaborado", firma(c.elaborado()));
		fila = dato(hoja, e, fila, ultimaColumna, "Revisado", firma(c.revisado()));
		fila = dato(hoja, e, fila, ultimaColumna, "Aprobado", firma(c.aprobado()));
		fila = dato(hoja, e, fila, ultimaColumna, "Generado", "SAD-UCB, " + fecha(generadoEn));
		fila++;

		int filaCabecera = fila;
		XSSFRow cabecera = hoja.createRow(fila++);
		celda(cabecera, 0, "N°", e.cabecera);
		celda(cabecera, 1, "Tipo", e.cabecera);
		celda(cabecera, 2, "Reg.", e.cabecera);
		for (int i = 0; i < columnas.titulos().size(); i++) {
			celda(cabecera, 3 + i, columnas.titulos().get(i), e.cabecera);
		}

		int primera = fila;
		int correlativo = 1;
		for (MuestreoElemento x : muestra) {
			XSSFRow r = hoja.createRow(fila++);
			numero(r, 0, correlativo++, e.entero);
			celda(r, 1, x.getTipo() == TipoMuestreoElemento.PARTIDA_ESPECIFICA ? "Partida específica" : "Sorteado", e.texto);
			numero(r, 2, x.getPosicion(), e.entero);
			PoblacionElemento registro = porPosicion.get(x.getPosicion());
			List<Object> valores = registro != null ? valores(m, registro) : valoresDeLaMuestra(x);
			escribirValores(r, 3, valores, columnas, e, false);
		}
		int ultima = fila - 1;

		if (columnas.importe() >= 0) {
			XSSFRow total = hoja.createRow(fila);
			int columnaImporte = 3 + columnas.importe();
			celda(total, columnaImporte - 1, "Total de la muestra", e.totalEtiqueta);
			suma(libro, total, columnaImporte, primera, ultima, e.totalMonto);
		}

		hoja.createFreezePane(0, filaCabecera + 1);
		hoja.setAutoFilter(new CellRangeAddress(filaCabecera, ultima, 0, anchos.length - 1));
		paraImprimir(hoja, filaCabecera);
	}

	// --- Hoja 2: la ficha de la prueba --------------------------------------------------------------

	private static void hojaFicha(XSSFWorkbook libro, Estilos e, Muestreo m) {
		XSSFSheet hoja = libro.createSheet("Ficha de la prueba");
		hoja.setColumnWidth(0, 26 * 256);
		hoja.setColumnWidth(1, 100 * 256);
		celda(hoja, 0, 0, "Ficha de la prueba — " + m.getNombre(), e.titulo);
		int fila = 2;
		String[][] campos = {
			{"Finalidad de la prueba", m.getFinalidadPrueba()},
			{"Cuenta examinada", m.getCuentaExaminada()},
			{"Objetivo de la prueba", m.getObjetivoPrueba()},
			{"Población probada", m.getPoblacionProbada()},
			{"Unidad de muestreo", m.getUnidadMuestreo()},
			{"Procedimiento", m.getProcedimiento()},
			{"Definición de error", m.getDefinicionError()},
			{"Justificación", m.getJustificacion()},
		};
		for (String[] campo : campos) {
			XSSFRow r = hoja.createRow(fila++);
			celda(r, 0, campo[0], e.etiqueta);
			celda(r, 1, campo[1] == null || campo[1].isBlank() ? "(sin completar)" : campo[1], e.parrafo);
		}
		paraImprimir(hoja, -1);
	}

	// --- Hoja 3: la población completa ------------------------------------------------------------

	private static void hojaPoblacion(
			XSSFWorkbook libro,
			Estilos e,
			Muestreo m,
			List<MuestreoElemento> muestra,
			List<PoblacionElemento> poblacion,
			Columnas columnas) {
		XSSFSheet hoja = libro.createSheet("Población");
		// Reg., las columnas del Excel y «En la muestra».
		int n = columnas.titulos().size();
		int[] anchos = new int[n + 2];
		anchos[0] = 8;
		System.arraycopy(columnas.anchos(), 0, anchos, 1, n);
		anchos[n + 1] = 24;
		anchos(hoja, anchos);

		// Por registro (su número 1..N, único en el muestreo): si es partida específica y cuántas veces salió sorteado
		// (más de una solo con duplicados).
		Map<Integer, Integer> vecesSorteado = new HashMap<>();
		Map<Integer, Boolean> especifica = new HashMap<>();
		for (MuestreoElemento x : muestra) {
			if (x.getTipo() == TipoMuestreoElemento.PARTIDA_ESPECIFICA) {
				especifica.put(x.getPosicion(), true);
			} else {
				vecesSorteado.merge(x.getPosicion(), 1, Integer::sum);
			}
		}

		XSSFRow cabecera = hoja.createRow(0);
		celda(cabecera, 0, "Reg.", e.cabecera);
		for (int i = 0; i < n; i++) {
			celda(cabecera, 1 + i, columnas.titulos().get(i), e.cabecera);
		}
		celda(cabecera, n + 1, "En la muestra", e.cabecera);
		int fila = 1;
		for (PoblacionElemento p : poblacion) {
			String marca = marca(especifica.containsKey(p.getPosicion()), vecesSorteado.getOrDefault(p.getPosicion(), 0));
			boolean enLaMuestra = !marca.isEmpty();
			XSSFRow r = hoja.createRow(fila++);
			numero(r, 0, p.getPosicion(), enLaMuestra ? e.enteroResaltado : e.entero);
			escribirValores(r, 1, valores(m, p), columnas, e, enLaMuestra);
			celda(r, n + 1, marca, enLaMuestra ? e.textoResaltado : e.texto);
		}
		int ultima = fila - 1;
		if (columnas.importe() >= 0) {
			XSSFRow total = hoja.createRow(fila);
			int columnaImporte = 1 + columnas.importe();
			celda(total, columnaImporte - 1, "Total de la población", e.totalEtiqueta);
			suma(libro, total, columnaImporte, 1, ultima, e.totalMonto);
		}

		hoja.createFreezePane(0, 1);
		hoja.setAutoFilter(new CellRangeAddress(0, Math.max(ultima, 1), 0, n + 1));
		paraImprimir(hoja, 0);
	}

	// --- Columnas y valores -------------------------------------------------------------------------

	private static Columnas columnas(Contexto c, Muestreo m, List<PoblacionElemento> poblacion) {
		if (m.getColumnasPoblacion() == null) {
			return new Columnas(
					List.of("N° de registro", "Código", "Cliente / descripción", "Saldo (" + c.simboloMoneda() + ")"),
					new int[] {14, 16, 46, 18},
					3);
		}
		List<String> titulos = m.getColumnasPoblacion();
		Integer importe = m.getMapeoPoblacion() == null ? null : m.getMapeoPoblacion().get("importe");
		// El ancho de cada columna, por lo que trae: el título y una muestra de los valores, entre 8 y 50 caracteres.
		int[] anchos = new int[titulos.size()];
		for (int i = 0; i < titulos.size(); i++) {
			int ancho = titulos.get(i).length();
			for (int k = 0; k < Math.min(poblacion.size(), 300); k++) {
				List<Object> d = poblacion.get(k).getDatos();
				if (d != null && i < d.size() && d.get(i) != null) {
					ancho = Math.max(ancho, d.get(i).toString().length());
				}
			}
			anchos[i] = Math.min(50, Math.max(8, ancho + 2));
		}
		return new Columnas(titulos, anchos, importe == null ? -1 : importe);
	}

	/** Los valores de un registro en las columnas de {@link #columnas}: la fila del Excel, o los cuatro de siempre. */
	private static List<Object> valores(Muestreo m, PoblacionElemento p) {
		if (m.getColumnasPoblacion() == null || p.getDatos() == null) {
			return java.util.Arrays.asList(p.getNumeroFila(), p.getCodigo(), p.getCliente(), p.getSaldo());
		}
		return p.getDatos();
	}

	private static List<Object> valoresDeLaMuestra(MuestreoElemento x) {
		return java.util.Arrays.asList(x.getNumeroRegistro(), x.getCodigo(), x.getCliente(), x.getSaldo());
	}

	/**
	 * Números como números (el importe con formato de miles y dos decimales; los enteros, como «0», para que un NIT o
	 * una cuenta no salgan en notación científica) y el resto como texto.
	 */
	private static void escribirValores(
			XSSFRow fila, int desde, List<Object> valores, Columnas columnas, Estilos e, boolean resaltado) {
		for (int i = 0; i < columnas.titulos().size(); i++) {
			Object v = i < valores.size() ? valores.get(i) : null;
			XSSFCell c = fila.createCell(desde + i);
			if (v instanceof Number numero) {
				BigDecimal valor = new BigDecimal(numero.toString());
				c.setCellValue(valor.doubleValue());
				if (i == columnas.importe()) {
					c.setCellStyle(resaltado ? e.montoResaltado : e.monto);
				} else if (valor.stripTrailingZeros().scale() <= 0) {
					c.setCellStyle(resaltado ? e.enteroResaltado : e.entero);
				} else {
					c.setCellStyle(resaltado ? e.decimalResaltado : e.decimal);
				}
			} else {
				if (v != null) {
					c.setCellValue(v.toString());
				}
				c.setCellStyle(resaltado ? e.textoResaltado : e.texto);
			}
		}
	}

	static String marca(boolean esEspecifica, int vecesSorteado) {
		if (esEspecifica) {
			return "Partida específica";
		}
		if (vecesSorteado == 0) {
			return "";
		}
		return vecesSorteado == 1 ? "Sorteado" : "Sorteado (" + vecesSorteado + " veces)";
	}

	// --- Textos -------------------------------------------------------------------------------------

	private static String encabezadoProyecto(Contexto c) {
		StringBuilder s = new StringBuilder(c.proyecto());
		if (c.entidad() != null && !c.entidad().isBlank()) {
			s.append(" · ").append(c.entidad());
		}
		if (c.periodo() != null && !c.periodo().isBlank()) {
			s.append(" · Gestión ").append(c.periodo());
		}
		return s.toString();
	}

	private static String poblacionDescrita(Contexto c, Muestreo m, int totalRegistros) {
		String nombre = m.getPoblacionNombre() == null ? "(sin nombre)" : m.getPoblacionNombre();
		boolean sinImporte = m.getMapeoPoblacion() != null && m.getMapeoPoblacion().get("importe") == null;
		String monto = sinImporte || m.getTotalMontoPoblacion() == null
				? ""
				: ", " + c.simboloMoneda() + " " + montoTexto(m.getTotalMontoPoblacion());
		return nombre + " — " + totalRegistros + " registros" + monto;
	}

	private static String montoTexto(BigDecimal valor) {
		// Como se escribe en Bolivia: punto de miles y coma decimal.
		String s = String.format(Locale.ROOT, "%,.2f", valor);
		return s.replace(',', '§').replace('.', ',').replace('§', '.');
	}

	private static String firma(Firma f) {
		if (f == null || f.nombre() == null) {
			return "pendiente";
		}
		return f.nombre() + (f.fecha() == null ? "" : " (" + fecha(f.fecha()) + ")");
	}

	private static String fecha(OffsetDateTime valor) {
		return valor == null ? "—" : valor.atZoneSameInstant(ZONA).format(FECHA_HORA);
	}

	// --- Celdas -------------------------------------------------------------------------------------

	/**
	 * Una fila "etiqueta: valor" del encabezado. La etiqueta ocupa las dos primeras columnas (la primera sola, "N°", es
	 * angosta) y el valor el resto del ancho; si no entra en una línea, la fila crece para mostrarlo entero.
	 */
	private static int dato(XSSFSheet hoja, Estilos e, int fila, int ultimaColumna, String etiqueta, String valor) {
		XSSFRow r = hoja.createRow(fila);
		celda(r, 0, etiqueta, e.etiqueta);
		celda(r, 2, valor, e.valor);
		hoja.addMergedRegion(new CellRangeAddress(fila, fila, 0, 1));
		hoja.addMergedRegion(new CellRangeAddress(fila, fila, 2, ultimaColumna));
		int ancho = 0;
		for (int i = 2; i <= ultimaColumna; i++) {
			ancho += hoja.getColumnWidth(i) / 256;
		}
		// Un "carácter" de ancho de columna es el de un dígito; el texto proporcional entra un poco más apretado.
		int lineas = Math.max(1, (int) Math.ceil(valor.length() / (ancho * 1.15)));
		if (lineas > 1) {
			r.setHeightInPoints(lineas * hoja.getDefaultRowHeightInPoints());
		}
		return fila + 1;
	}

	private static void celda(XSSFSheet hoja, int fila, int columna, String valor, XSSFCellStyle estilo) {
		XSSFRow r = hoja.getRow(fila) == null ? hoja.createRow(fila) : hoja.getRow(fila);
		celda(r, columna, valor, estilo);
	}

	private static void celda(XSSFRow fila, int columna, String valor, XSSFCellStyle estilo) {
		XSSFCell c = fila.createCell(columna);
		if (valor != null) {
			c.setCellValue(valor);
		}
		c.setCellStyle(estilo);
	}

	private static void numero(XSSFRow fila, int columna, Integer valor, XSSFCellStyle estilo) {
		XSSFCell c = fila.createCell(columna);
		if (valor != null) {
			c.setCellValue(valor);
		}
		c.setCellStyle(estilo);
	}

	/** Una suma como fórmula, con el valor ya calculado: hay visores que no recalculan al abrir. */
	private static void suma(XSSFWorkbook libro, XSSFRow fila, int columna, int primera, int ultima, XSSFCellStyle estilo) {
		XSSFCell c = fila.createCell(columna);
		c.setCellStyle(estilo);
		if (ultima < primera) {
			c.setCellValue(0);
			return;
		}
		String letra = CellReference.convertNumToColString(columna);
		c.setCellFormula("SUM(" + letra + (primera + 1) + ":" + letra + (ultima + 1) + ")");
		libro.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(c);
	}

	private static void anchos(XSSFSheet hoja, int[] anchos) {
		for (int i = 0; i < anchos.length; i++) {
			hoja.setColumnWidth(i, anchos[i] * 256);
		}
	}

	/** Horizontal, a una página de ancho, y la cabecera de la tabla repetida en cada página. */
	private static void paraImprimir(XSSFSheet hoja, int filaCabecera) {
		hoja.getPrintSetup().setLandscape(true);
		hoja.setFitToPage(true);
		hoja.getPrintSetup().setFitWidth((short) 1);
		hoja.getPrintSetup().setFitHeight((short) 0);
		if (filaCabecera >= 0) {
			hoja.setRepeatingRows(new CellRangeAddress(filaCabecera, filaCabecera, -1, -1));
		}
	}

	// --- Estilos ------------------------------------------------------------------------------------

	private static final class Estilos {
		final XSSFCellStyle titulo;
		final XSSFCellStyle subtitulo;
		final XSSFCellStyle etiqueta;
		final XSSFCellStyle valor;
		final XSSFCellStyle parrafo;
		final XSSFCellStyle cabecera;
		final XSSFCellStyle texto;
		final XSSFCellStyle entero;
		final XSSFCellStyle monto;
		final XSSFCellStyle decimal;
		final XSSFCellStyle textoResaltado;
		final XSSFCellStyle enteroResaltado;
		final XSSFCellStyle montoResaltado;
		final XSSFCellStyle decimalResaltado;
		final XSSFCellStyle totalEtiqueta;
		final XSSFCellStyle totalMonto;

		Estilos(XSSFWorkbook libro) {
			short formatoMonto = libro.createDataFormat().getFormat(FORMATO_MONTO);

			XSSFFont fuenteTitulo = libro.createFont();
			fuenteTitulo.setBold(true);
			fuenteTitulo.setFontHeightInPoints((short) 14);
			fuenteTitulo.setColor(color(AZUL));
			titulo = libro.createCellStyle();
			titulo.setFont(fuenteTitulo);

			XSSFFont fuenteGris = libro.createFont();
			fuenteGris.setColor(color(GRIS_TEXTO));
			subtitulo = libro.createCellStyle();
			subtitulo.setFont(fuenteGris);

			XSSFFont negrita = libro.createFont();
			negrita.setBold(true);
			etiqueta = libro.createCellStyle();
			etiqueta.setFont(negrita);
			etiqueta.setVerticalAlignment(VerticalAlignment.TOP);

			valor = libro.createCellStyle();
			valor.setVerticalAlignment(VerticalAlignment.TOP);
			valor.setWrapText(true);

			parrafo = libro.createCellStyle();
			parrafo.setWrapText(true);
			parrafo.setVerticalAlignment(VerticalAlignment.TOP);

			XSSFFont fuenteCabecera = libro.createFont();
			fuenteCabecera.setBold(true);
			fuenteCabecera.setColor(color("FFFFFF"));
			cabecera = conBordes(libro.createCellStyle());
			cabecera.setFont(fuenteCabecera);
			cabecera.setFillForegroundColor(color(AZUL));
			cabecera.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			cabecera.setWrapText(true);
			cabecera.setVerticalAlignment(VerticalAlignment.CENTER);
			cabecera.setAlignment(HorizontalAlignment.CENTER);

			texto = conBordes(libro.createCellStyle());
			entero = conBordes(libro.createCellStyle());
			entero.setAlignment(HorizontalAlignment.RIGHT);
			// "0" y no General: un entero largo (un NIT, una cuenta) en General se ve en notación científica.
			entero.setDataFormat(libro.createDataFormat().getFormat("0"));
			decimal = conBordes(libro.createCellStyle());
			monto = conBordes(libro.createCellStyle());
			monto.setDataFormat(formatoMonto);

			textoResaltado = resaltado(libro, texto);
			enteroResaltado = resaltado(libro, entero);
			montoResaltado = resaltado(libro, monto);
			decimalResaltado = resaltado(libro, decimal);

			totalEtiqueta = libro.createCellStyle();
			totalEtiqueta.setFont(negrita);
			totalEtiqueta.setAlignment(HorizontalAlignment.RIGHT);
			totalMonto = libro.createCellStyle();
			totalMonto.setFont(negrita);
			totalMonto.setDataFormat(formatoMonto);
			totalMonto.setBorderTop(BorderStyle.DOUBLE);
		}

		private static XSSFCellStyle conBordes(XSSFCellStyle estilo) {
			estilo.setBorderTop(BorderStyle.THIN);
			estilo.setBorderBottom(BorderStyle.THIN);
			estilo.setBorderLeft(BorderStyle.THIN);
			estilo.setBorderRight(BorderStyle.THIN);
			XSSFColor borde = color(GRIS_BORDE);
			estilo.setTopBorderColor(borde);
			estilo.setBottomBorderColor(borde);
			estilo.setLeftBorderColor(borde);
			estilo.setRightBorderColor(borde);
			return estilo;
		}

		/** Las filas de la población que salieron en la muestra, en celeste: se ven sin filtrar. */
		private static XSSFCellStyle resaltado(XSSFWorkbook libro, XSSFCellStyle base) {
			XSSFCellStyle estilo = libro.createCellStyle();
			estilo.cloneStyleFrom(base);
			estilo.setFillForegroundColor(color(AZUL_CLARO));
			estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			return estilo;
		}

		private static XSSFColor color(String hex) {
			return new XSSFColor(HexFormat.of().parseHex(hex), null);
		}
	}

}
