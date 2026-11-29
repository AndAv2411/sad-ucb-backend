package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPreviewDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.HojaExcelDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.SaldoIlegible;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Parseo de los Excel de población de muestreo (.xlsx únicamente). Sin acceso a base de datos.
 *
 * <p>**Hoja** (2026-09-22): hasta esta fecha se leía siempre la primera ({@code getSheetAt(0)}), y un Excel con la
 * población en otra hoja se importaba mal sin avisar —la vista previa mostraba una carátula o un resumen—. Ahora la
 * vista previa lista las hojas visibles y las dos operaciones reciben la elegida. Sin elegir, se usa la primera
 * **visible**: una oculta suele ser una tabla auxiliar, no la población.
 *
 * <p>**Planillas reales** (2026-09-22, a partir de la de BEBA). Una planilla de cuentas por cobrar trae cosas que no
 * son clientes, y antes cualquiera de ellas cortaba la importación entera:
 * <ul>
 *   <li>La fila de **totales** (o un subtotal): tiene saldo pero ni número, ni código, ni cliente. Se salta y se
 *       informa.
 *   <li>Un cliente **sin saldo**: se omite y se informa con su fila (decisión del usuario), en vez de fallar.
 *   <li>Saldos **escritos como texto**, en formato boliviano y con guiones tipográficos para el negativo: ver
 *       {@link MontoExcel}.
 *   <li>Celdas con **fórmula**: se lee el resultado que Excel dejó guardado, no el texto de la fórmula.
 * </ul>
 * Código, cliente y número de registro son **opcionales** (un índice {@code null}): sin número de registro se usa el
 * de la fila del Excel, que sigue sirviendo para ordenar la población y ubicar cada cliente en el archivo.
 *
 * <p><b>Revisión con una batería de planillas difíciles</b> (2026-10-08):
 * <ul>
 *   <li>Una <b>fórmula sin resultado guardado</b> (un libro generado por un programa, que nunca abrió Excel) se leía
 *       como 0, sin aviso: el saldo quedaba en cero. Ahora, en el número o el saldo, se rechaza con su fila; en las
 *       demás columnas queda vacía.
 *   <li>Un <b>error de Excel</b> guardado como resultado de una fórmula ({@code #N/A}, {@code #REF!}) se leía como celda
 *       vacía: el registro entraba sin saldo, sin aviso, mientras el mismo error escrito como valor rechazaba el
 *       archivo. Ahora los dos se rechazan igual, diciendo cuál es.
 *   <li>Las <b>notas al pie</b> («Elaborado por…» en la columna del número, «Montos en Bs» en la descripción) rechazaban
 *       el archivo entero o entraban como un registro más. Se saltan y se avisan, como los totales.
 *   <li>El <b>importe</b> se guarda en la fila ya interpretado: un saldo escrito como texto («2.181,61») quedaba como
 *       texto, y la columna se ordenaba alfabéticamente, no tenía filtros numéricos y no entraba en las sumas.
 * </ul>
 */
@Component
public class PoblacionExcelParser {

	/**
	 * Cuántas filas trae cada tanda de la vista previa (2026-09-24: eran 15, fijas y sin forma de ver más).
	 *
	 * <p>Con 15 filas fijas, una planilla con carátula o con varias líneas de título antes de la tabla era
	 * <b>imposible de mapear</b>: la fila del encabezado ni siquiera aparecía en la lista para elegirla, y sin
	 * elegirla no hay importación. La de BEBA lo tiene en la fila 7, o sea que el caso conocido pasaba raspando.
	 * Ahora son 30 por tanda y el cliente puede pedir las siguientes con {@code desdeFila}.
	 */
	private static final int FILAS_POR_TANDA = 30;

	/** Largos de {@code poblacion_elemento.codigo} y {@code .cliente} (V1). Pasarse era un 500 al insertar. */
	static final int MAX_CODIGO = 50;
	static final int MAX_CLIENTE = 200;

	/**
	 * Lo que devuelve la importación: las columnas del Excel (los nombres del encabezado), los registros a guardar y lo
	 * que hay que avisar. Desde V39 un registro sin saldo <b>no</b> se deja afuera: se importa sin saldo.
	 *
	 * @param filasNoDatos filas saltadas porque no identifican a ningún registro (vacías salvo el importe)
	 * @param filasTotales filas saltadas porque dicen «total» o «subtotal» donde iría la identificación
	 * @param filasOcultas filas que estaban ocultas (o filtradas) en el Excel y se importaron igual
	 * @param valoresRecortados códigos o descripciones más largos que su columna, recortados (la fila completa queda)
	 * @param celdasCompletadas celdas vacías por estar combinadas con la de arriba, completadas con su valor
	 * @param filasNotas filas saltadas por ser notas o firmas, no registros (2026-10-08)
	 * @param saldosIlegibles saldos que no son un monto: el registro entró sin saldo (2026-10-09)
	 * @param columnasDelExcel la columna del Excel (0 = A) de cada una de {@code columnas}: una sin nombre ni datos no
	 *     se guarda, así que los índices pueden no coincidir (2026-10-09)
	 */
	public record ResultadoParseo(
			List<String> columnas,
			List<FilaPoblacionDto> filas,
			List<Integer> filasNoDatos,
			List<Integer> filasTotales,
			List<Integer> filasOcultas,
			int valoresRecortados,
			int celdasCompletadas,
			List<Integer> filasNotas,
			List<SaldoIlegible> saldosIlegibles,
			List<Integer> columnasDelExcel) {

		/** Dónde quedó una columna del Excel entre las que se guardan; {@code null} si no se eligió. */
		public Integer indiceDe(Integer columnaExcel) {
			if (columnaExcel == null) {
				return null;
			}
			int i = columnasDelExcel.indexOf(columnaExcel);
			return i < 0 ? null : i;
		}
	}

	/**
	 * {@code desdeFila} es 1-based, como lo ve el usuario en Excel; {@code null} o menos de 1 se toma como la
	 * primera. Se devuelven hasta {@link #FILAS_POR_TANDA} filas desde ahí, más el total de la hoja para que el
	 * cliente sepa si quedan más.
	 */
	public PoblacionVistaPreviaResponse previsualizar(byte[] contenido, Integer hoja, Integer desdeFila) {
		try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			int indiceHoja = resolverHoja(workbook, hoja);
			Sheet sheet = workbook.getSheetAt(indiceHoja);
			DataFormatter formatter = new DataFormatter();
			List<FilaPreviewDto> filas = new ArrayList<>();
			int ultimoIndice = ultimaFilaConContenido(sheet, formatter);
			int totalFilas = ultimoIndice + 1;
			int primera = (desdeFila == null || desdeFila < 1) ? 0 : desdeFila - 1;
			int ultimaFila = Math.min(ultimoIndice, primera + FILAS_POR_TANDA - 1);
			for (int i = primera; i <= ultimaFila; i++) {
				Row row = sheet.getRow(i);
				if (row == null) {
					continue;
				}
				List<String> celdas = new ArrayList<>();
				for (int c = 0; c < row.getLastCellNum(); c++) {
					celdas.add(texto(row.getCell(c), formatter));
				}
				filas.add(new FilaPreviewDto(i + 1, celdas));
			}
			return new PoblacionVistaPreviaResponse(
					hojasVisibles(workbook), indiceHoja, filas, primera + 1, ultimaFila + 1, totalFilas);
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: está dañado o incompleto.");
		} catch (ArchivoInvalidoException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			throw new ArchivoInvalidoException("El archivo no es un libro de Excel (.xlsx) válido: no se pudo abrir.");
		}
	}

	/**
	 * {@code filaHeader} es 1-based (tal cual lo ve el usuario en la vista previa); los datos arrancan en la fila
	 * siguiente. Cualquiera de las cuatro columnas puede ser {@code null}: el Excel no la trae. Desde V39 también el
	 * saldo (muestreo aleatorio simple de registros, no monetario), y una celda de saldo vacía deja el registro sin
	 * saldo en vez de omitirlo. Hace falta al menos una columna: eso lo valida quien llama.
	 *
	 * <p><b>Poblaciones de cualquier tipo</b> (2026-10-01, probado con inventarios, facturas, activos fijos, nóminas,
	 * contratos y reportes contables):
	 * <ul>
	 *   <li>Se guarda la <b>fila completa</b> y los nombres de las columnas, no solo los cuatro datos del sistema.
	 *   <li>Un número largo en formato General (un NIT, una cuenta bancaria) se lee entero: antes salía
	 *       «1,23457E+12».
	 *   <li>El número de registro admite hasta 18 cifras: un N° de factura de 11 se guardaba como 2147483647.
	 *   <li>Una fila que dice «total» o «subtotal» donde iría la identificación se salta y se avisa: entraba como un
	 *       registro más y duplicaba el total de la población.
	 *   <li>Un código o una descripción más largos que su columna se recortan y se avisa, en vez de rechazar el archivo.
	 *   <li>Las celdas combinadas hacia abajo (un cliente para varias facturas) se completan con su valor, salvo en el
	 *       importe, que se duplicaría.
	 *   <li>Las filas ocultas se importan igual, y se avisa cuáles eran.
	 * </ul>
	 */
	public ResultadoParseo parsearConMapeo(
			byte[] contenido, Integer hoja, int filaHeader, Integer colNumeroFila, Integer colCodigo, Integer colCliente,
			Integer colSaldo) {
		try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			Sheet sheet = workbook.getSheetAt(resolverHoja(workbook, hoja));
			DataFormatter formatter = new DataFormatter();
			CeldasCombinadas combinadas = new CeldasCombinadas(sheet, colSaldo);
			int ancho = anchoDeLaTabla(sheet, filaHeader);

			List<FilaPoblacionDto> filas = new ArrayList<>();
			List<Integer> noDatos = new ArrayList<>();
			List<Integer> totales = new ArrayList<>();
			List<Integer> ocultas = new ArrayList<>();
			List<Integer> notas = new ArrayList<>();
			List<SaldoIlegible> ilegibles = new ArrayList<>();
			int recortados = 0;
			// Sin ninguna columna que identifique al registro no hay forma de reconocer la fila de totales.
			boolean hayIdentificacion = colNumeroFila != null || colCodigo != null || colCliente != null;

			for (int i = filaHeader; i <= sheet.getLastRowNum(); i++) {
				Row row = sheet.getRow(i);
				if (row == null) {
					continue;
				}
				int numeroFilaExcel = i + 1;
				String numeroFilaTexto = celdaTexto(row, colNumeroFila, formatter, combinadas);
				String codigoTexto = celdaTexto(row, colCodigo, formatter, combinadas);
				String clienteTexto = celdaTexto(row, colCliente, formatter, combinadas);
				String saldoTexto = celdaTexto(row, colSaldo, formatter, combinadas);
				// Un error de Excel en el saldo se lee como celda vacía: se toma por lo que dice («#N/A»), para que la fila
				// no pase por vacía ni por nota, y entre sin saldo con aviso, como cualquier saldo que no es un monto.
				String errorSaldo = colSaldo == null ? null : errorDeExcel(combinadas.para(row, colSaldo));
				if (errorSaldo != null) {
					saldoTexto = errorSaldo;
				}

				boolean sinIdentificacion = numeroFilaTexto.isBlank() && codigoTexto.isBlank() && clienteTexto.isBlank();
				if (sinIdentificacion && saldoTexto.isBlank()) {
					continue; // fila vacía
				}
				if (hayIdentificacion && sinIdentificacion) {
					noDatos.add(numeroFilaExcel); // totales sin rótulo: tienen importe pero no son un registro
					continue;
				}
				if (esFilaDeTotal(numeroFilaTexto, codigoTexto, clienteTexto)) {
					totales.add(numeroFilaExcel);
					continue;
				}
				if (saldoTexto.isBlank()
						&& esFilaDeNotas(colNumeroFila, colCodigo, colSaldo, numeroFilaTexto, codigoTexto, clienteTexto,
								colNumeroFila == null ? null : celda(row, colNumeroFila, combinadas))) {
					notas.add(numeroFilaExcel);
					continue;
				}
				verificarCelda(row, colNumeroFila, numeroFilaExcel, "el número de registro", combinadas);
				verificarCalculada(row, colSaldo, numeroFilaExcel, "el saldo", combinadas);

				Long numeroFila = colNumeroFila == null
						? Long.valueOf(numeroFilaExcel)
						: parsearEntero(numeroFilaTexto, celda(row, colNumeroFila, combinadas));
				if (numeroFila == null) {
					throw new ArchivoInvalidoException(
							"Fila %d del Excel: la columna de número de registro no es un número entero ('%s'). Si es un "
									.formatted(numeroFilaExcel, numeroFilaTexto)
									+ "código (por ejemplo, un número de factura con letras), elígela como código.");
				}
				BigDecimal saldo = saldoTexto.isBlank() || errorSaldo != null
						? null
						: parsearDecimal(saldoTexto, row.getCell(colSaldo));
				if (!saldoTexto.isBlank() && saldo == null) {
					// «N/A», «s/d», «#DIV/0!»: el registro entra sin saldo y se avisa (decisión del autor, 2026-10-09; antes
					// rechazaba el archivo entero). Si ningún saldo es legible, se rechaza abajo: es otra columna.
					ilegibles.add(new SaldoIlegible(numeroFilaExcel, recortar(saldoTexto.strip(), 40)));
				}
				if (codigoTexto.length() > MAX_CODIGO || clienteTexto.length() > MAX_CLIENTE) {
					recortados++;
				}
				if (row.getZeroHeight()) {
					ocultas.add(numeroFilaExcel);
				}
				filas.add(new FilaPoblacionDto(
						numeroFila,
						valorONull(recortar(codigoTexto, MAX_CODIGO)),
						valorONull(recortar(clienteTexto, MAX_CLIENTE)),
						saldo,
						datosDeLaFila(row, ancho, formatter, combinadas, colSaldo, saldo)));
			}
			if (!ilegibles.isEmpty() && filas.stream().allMatch(f -> f.saldo() == null)) {
				SaldoIlegible primero = ilegibles.getFirst();
				throw new ArchivoInvalidoException(("Ninguna celda de la columna del saldo es un monto (en la fila %d dice «%s»). "
						+ "Revisa que la columna elegida como saldo sea la de los importes.").formatted(primero.fila(), primero.valor()));
			}
			Columnas columnas = columnas(
					sheet.getRow(filaHeader - 1), ancho, formatter, filas, colNumeroFila, colCodigo, colCliente, colSaldo);
			return new ResultadoParseo(
					columnas.nombres(), columnas.recortar(filas, ancho), noDatos, totales, ocultas, recortados,
					combinadas.completadas(), notas, ilegibles, columnas.delExcel());
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: está dañado o incompleto.");
		} catch (ArchivoInvalidoException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			// Simetría con previsualizar: un ZIP que no es un libro de Excel reventaba acá con una excepción de
			// POI, o sea un 500. La vista previa lo convertía en 400 desde el principio; esto no.
			throw new ArchivoInvalidoException("El archivo no es un libro de Excel (.xlsx) válido: no se pudo abrir.");
		}
	}

	/**
	 * «Total», «TOTAL GENERAL», «Subtotal exigible», «Sub-total», «Totales»… escrito donde iría la identificación, y nada
	 * que identifique a un registro en las otras columnas. Un cliente llamado «Total Distribuidora S.A.» con su código
	 * no se confunde: el código lo identifica. Si el único dato es ese nombre, se salta y se avisa con su fila.
	 */
	static boolean esFilaDeTotal(String numero, String codigo, String descripcion) {
		List<String> presentes = new ArrayList<>();
		for (String t : List.of(numero, codigo, descripcion)) {
			if (!t.isBlank()) {
				presentes.add(t);
			}
		}
		return !presentes.isEmpty() && presentes.stream().allMatch(t -> ROTULO_TOTAL.matcher(t.strip()).find());
	}

	private static final Pattern ROTULO_TOTAL = Pattern.compile("(?iu)^(sub\\s*-?\\s*)?totale?s?\\b");

	/**
	 * Una nota o una firma al pie de la tabla, sin importe (2026-10-08): «Elaborado por: Juan Pérez» escrito en la
	 * columna del número, o «Montos expresados en bolivianos» en la de la descripción, cuando el registro se identifica
	 * por número o código. Rechazaban el archivo entero, o entraban como un registro sin saldo. Con importe no es una
	 * nota: es un dato con problemas, y se informa como tal.
	 */
	static boolean esFilaDeNotas(
			Integer colNumero, Integer colCodigo, Integer colSaldo, String numero, String codigo, String descripcion,
			Cell celdaNumero) {
		// Una frase (con espacios) donde va el número, en una población con importe. Un código sin espacios («F-001»)
		// no: es un número de factura mal mapeado, y se rechaza con su explicación más abajo.
		boolean numeroConTexto = colNumero != null && colSaldo != null && !numero.isBlank() && !esNumerica(celdaNumero)
				&& MontoExcel.interpretar(numero) == null && numero.strip().contains(" ");
		boolean soloDescripcion = (colNumero != null || colCodigo != null) && numero.isBlank() && codigo.isBlank()
				&& !descripcion.isBlank();
		return numeroConTexto || soloDescripcion;
	}

	/**
	 * El número de registro tiene que ser un valor: una fórmula sin resultado guardado se leía como 0, y un error de
	 * Excel guardado como resultado, como una celda vacía. Los dos se rechazan diciendo la fila y qué hacer. En el saldo,
	 * desde el 2026-10-09, solo lo primero ({@link #verificarCalculada}): un error de Excel entra sin saldo, con aviso.
	 */
	private static void verificarCelda(Row row, Integer columna, int fila, String que, CeldasCombinadas combinadas) {
		if (columna == null || columna < 0) {
			return;
		}
		verificarCalculada(row, columna, fila, que, combinadas);
		Cell cell = combinadas.para(row, columna);
		String error = errorDeExcel(cell);
		if (error != null) {
			throw new ArchivoInvalidoException("Fila %d del Excel: %s tiene un error de Excel (%s). Corrígelo en el archivo y vuelve a subirlo."
					.formatted(fila, que, error));
		}
	}

	/**
	 * Una fórmula sin resultado guardado no se puede leer: el valor que tendría no está en el archivo. Se rechaza: abrir
	 * el libro en Excel y guardarlo lo arregla, y entrarían todos los saldos.
	 */
	private static void verificarCalculada(Row row, Integer columna, int fila, String que, CeldasCombinadas combinadas) {
		if (columna == null || columna < 0) {
			return;
		}
		if (sinResultado(combinadas.para(row, columna))) {
			throw new ArchivoInvalidoException(("Fila %d del Excel: %s es una fórmula sin resultado guardado (el archivo no "
					+ "se abrió nunca en Excel). Ábrelo en Excel, guárdalo y vuelve a subirlo.").formatted(fila, que));
		}
	}

	/**
	 * Una fórmula que Excel nunca calculó: el archivo no guarda su resultado ({@code <v>}), o lo guarda vacío, como hacen
	 * algunos programas que generan planillas. Un texto vacío como resultado de una fórmula de texto sí es un resultado.
	 */
	static boolean sinResultado(Cell cell) {
		if (cell == null || cell.getCellType() != CellType.FORMULA || !(cell instanceof XSSFCell x)) {
			return false;
		}
		String v = x.getCTCell().isSetV() ? x.getCTCell().getV() : null;
		return v == null || (v.isEmpty() && cell.getCachedFormulaResultType() != CellType.STRING);
	}

	/** «#N/A», «#DIV/0!»…: escrito como valor o guardado como resultado de una fórmula; {@code null} si no es un error. */
	private static String errorDeExcel(Cell cell) {
		if (cell == null) {
			return null;
		}
		boolean esError = cell.getCellType() == CellType.ERROR
				|| (cell.getCellType() == CellType.FORMULA && !sinResultado(cell) && cell.getCachedFormulaResultType() == CellType.ERROR);
		if (!esError) {
			return null;
		}
		try {
			return FormulaError.forInt(cell.getErrorCellValue()).getString();
		} catch (IllegalArgumentException ex) {
			return "#ERROR";
		}
	}

	/** Hasta dónde llega la tabla: la última columna con algo, entre el encabezado y los datos. */
	private static int anchoDeLaTabla(Sheet sheet, int filaHeader) {
		int ancho = 0;
		for (int i = Math.max(0, filaHeader - 1); i <= sheet.getLastRowNum(); i++) {
			Row row = sheet.getRow(i);
			if (row != null) {
				ancho = Math.max(ancho, row.getLastCellNum());
			}
		}
		return ancho;
	}

	/** Las columnas que se guardan, con su nombre, y en qué columna del Excel estaba cada una. */
	private record Columnas(List<String> nombres, List<Integer> delExcel) {

		/** La fila completa, solo con las columnas que se guardan. */
		List<FilaPoblacionDto> recortar(List<FilaPoblacionDto> filas, int ancho) {
			if (delExcel.size() == ancho) {
				return filas;
			}
			List<FilaPoblacionDto> recortadas = new ArrayList<>(filas.size());
			for (FilaPoblacionDto f : filas) {
				List<Object> datos = new ArrayList<>(delExcel.size());
				for (int c : delExcel) {
					datos.add(c < f.datos().size() ? f.datos().get(c) : null);
				}
				recortadas.add(new FilaPoblacionDto(f.numeroFila(), f.codigo(), f.cliente(), f.saldo(), datos));
			}
			return recortadas;
		}
	}

	/**
	 * Lo que dice el encabezado; una columna sin nombre se llama por su letra, como en Excel. Desde el 2026-10-09:
	 * <ul>
	 *   <li>Una columna <b>sin nombre y sin ningún dato</b> (un margen a la izquierda, una de separación) no se guarda,
	 *       salvo que se haya elegido: aparecía como «Columna A» en la tabla y en los filtros, vacía.
	 *   <li>Dos columnas <b>con el mismo nombre</b> se distinguen por su letra («Saldo (C)», «Saldo (F)»): en los filtros
	 *       se veían iguales.
	 * </ul>
	 */
	private Columnas columnas(
			Row encabezado, int ancho, DataFormatter formatter, List<FilaPoblacionDto> filas, Integer... elegidas) {
		List<Integer> mapeadas = Arrays.stream(elegidas).filter(Objects::nonNull).toList();
		List<Integer> delExcel = new ArrayList<>();
		List<String> titulos = new ArrayList<>();
		for (int c = 0; c < ancho; c++) {
			String titulo = encabezado == null ? "" : texto(encabezado.getCell(c), formatter).strip();
			int columna = c;
			boolean sinDatos = filas.stream().allMatch(f -> columna >= f.datos().size() || f.datos().get(columna) == null);
			if (titulo.isEmpty() && sinDatos && !mapeadas.contains(c)) {
				continue;
			}
			delExcel.add(c);
			titulos.add(titulo.isEmpty() ? "Columna " + CellReference.convertNumToColString(c) : titulo);
		}
		Map<String, Long> veces = titulos.stream()
				.collect(Collectors.groupingBy(NombreComparable::de, Collectors.counting()));
		List<String> nombres = new ArrayList<>(titulos.size());
		for (int i = 0; i < titulos.size(); i++) {
			String titulo = titulos.get(i);
			nombres.add(veces.get(NombreComparable.de(titulo)) > 1
					? titulo + " (" + CellReference.convertNumToColString(delExcel.get(i)) + ")"
					: titulo);
		}
		return new Columnas(nombres, delExcel);
	}

	/**
	 * La fila completa: números como números (salvo fechas), lo demás como se ve. El importe, ya interpretado
	 * (2026-10-08): escrito como texto quedaba como texto, y su columna no se podía ordenar ni sumar.
	 */
	private List<Object> datosDeLaFila(
			Row row, int ancho, DataFormatter formatter, CeldasCombinadas combinadas, Integer colSaldo, BigDecimal saldo) {
		List<Object> datos = new ArrayList<>(ancho);
		for (int c = 0; c < ancho; c++) {
			if (colSaldo != null && c == colSaldo) {
				datos.add(saldo == null ? null : saldo.stripTrailingZeros());
				continue;
			}
			Cell cell = celda(row, c, combinadas);
			if (esNumerica(cell) && !DateUtil.isCellDateFormatted(cell)) {
				datos.add(BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros());
			} else {
				String t = texto(cell, formatter).strip();
				datos.add(t.isEmpty() ? null : t);
			}
		}
		return datos;
	}

	private static String recortar(String texto, int maximo) {
		return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
	}

	/**
	 * Celdas combinadas hacia abajo: en Excel se ve el valor en todas las filas del bloque, pero solo la primera lo
	 * tiene. Una cartera con el cliente combinado para sus tres facturas perdía las dos últimas, tomadas por subtotales.
	 * La columna del importe no se completa: repetir un monto en varias filas lo sumaría varias veces.
	 */
	private static final class CeldasCombinadas {
		private final Map<Long, Cell> primeraDe = new HashMap<>();
		private int completadas;

		CeldasCombinadas(Sheet sheet, Integer columnaImporte) {
			for (CellRangeAddress rango : sheet.getMergedRegions()) {
				if (rango.getFirstRow() == rango.getLastRow()) {
					continue; // combinada solo a lo ancho: no hay filas que completar
				}
				Row primeraFila = sheet.getRow(rango.getFirstRow());
				for (int c = rango.getFirstColumn(); c <= rango.getLastColumn(); c++) {
					if (columnaImporte != null && c == columnaImporte) {
						continue;
					}
					Cell primera = primeraFila == null ? null : primeraFila.getCell(c);
					for (int r = rango.getFirstRow() + 1; r <= rango.getLastRow(); r++) {
						primeraDe.put(clave(r, c), primera);
					}
				}
			}
		}

		Cell para(Row row, int columna) {
			Cell propia = row.getCell(columna);
			boolean vacia = propia == null || propia.getCellType() == CellType.BLANK;
			Cell primera = vacia ? primeraDe.get(clave(row.getRowNum(), columna)) : null;
			return primera != null ? primera : propia;
		}

		void contar() {
			completadas++;
		}

		int completadas() {
			return completadas;
		}

		private static long clave(int fila, int columna) {
			return (long) fila * 100_000 + columna;
		}
	}

	private static Cell celda(Row row, int columna, CeldasCombinadas combinadas) {
		return combinadas.para(row, columna);
	}

	/**
	 * Índice de la última fila con <b>algo escrito</b>, o -1 si la hoja está vacía.
	 *
	 * <p>No sirve {@code getLastRowNum()}: cuenta las filas que existen como objeto, y una planilla real trae
	 * cientos de filas formateadas y vacías después del último dato. Medido con la de BEBA: los datos terminan en
	 * la 472 y la hoja declara <b>1000</b>. Con ese número el usuario leía "mostrando las filas 1–30 de 1000"
	 * sobre un archivo de 472, y el botón de ver más seguía ofreciendo tandas en blanco mucho después del final.
	 *
	 * <p>Se recorre desde el final hacia atrás: en el caso normal el último dato está cerca del último renglón,
	 * así que se corta enseguida.
	 */
	private int ultimaFilaConContenido(Sheet sheet, DataFormatter formatter) {
		for (int i = sheet.getLastRowNum(); i >= 0; i--) {
			Row row = sheet.getRow(i);
			if (row == null) {
				continue;
			}
			for (int c = 0; c < row.getLastCellNum(); c++) {
				if (!texto(row.getCell(c), formatter).isBlank()) {
					return i;
				}
			}
		}
		return -1;
	}

	/**
	 * La hoja pedida, validada: tiene que existir y estar visible. Sin pedir ninguna, la primera visible. Una hoja
	 * oculta no se ofrece en la vista previa, así que pedirla es un error del cliente, no una elección.
	 */
	private int resolverHoja(Workbook workbook, Integer hoja) {
		if (hoja == null) {
			for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
				if (esVisible(workbook, i)) {
					return i;
				}
			}
			throw new ArchivoInvalidoException("El archivo no tiene ninguna hoja visible");
		}
		if (hoja < 0 || hoja >= workbook.getNumberOfSheets() || !esVisible(workbook, hoja)) {
			throw new ArchivoInvalidoException("La hoja %d no existe en el archivo o está oculta".formatted(hoja));
		}
		return hoja;
	}

	private List<HojaExcelDto> hojasVisibles(Workbook workbook) {
		List<HojaExcelDto> hojas = new ArrayList<>();
		for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
			if (esVisible(workbook, i)) {
				hojas.add(new HojaExcelDto(i, workbook.getSheetName(i)));
			}
		}
		return hojas;
	}

	// isSheetHidden cubre también las "muy ocultas" (las que solo se muestran desde VBA).
	private boolean esVisible(Workbook workbook, int indice) {
		return !workbook.isSheetHidden(indice) && !workbook.isSheetVeryHidden(indice);
	}

	private String celdaTexto(Row row, Integer columna, DataFormatter formatter, CeldasCombinadas combinadas) {
		if (columna == null || columna < 0) {
			return "";
		}
		Cell propia = row.getCell(columna);
		Cell cell = combinadas.para(row, columna);
		if (cell != propia) {
			combinadas.contar();
		}
		return texto(cell, formatter).trim();
	}

	/**
	 * Lo que se ve en la celda. Una fórmula se lee por el **resultado que Excel dejó guardado**: sin esto, el
	 * {@code DataFormatter} devuelve el texto de la fórmula ("=SUMA(K8:K470)") y un saldo calculado no se podía importar.
	 */
	private String texto(Cell cell, DataFormatter formatter) {
		if (cell == null) {
			return "";
		}
		if (sinResultado(cell)) {
			return ""; // nunca calculada: no hay qué mostrar (en el número y el saldo, se rechaza aparte)
		}
		if (cell.getCellType() == CellType.BOOLEAN) {
			return cell.getBooleanCellValue() ? "VERDADERO" : "FALSO";
		}
		if (cell.getCellType() == CellType.FORMULA) {
			return switch (cell.getCachedFormulaResultType()) {
				case NUMERIC -> esFormatoGeneral(cell)
						? numeroGeneral(
								cell.getNumericCellValue(),
								formatter.formatRawCellContents(cell.getNumericCellValue(), 0, "General"))
						: formatter.formatRawCellContents(
								cell.getNumericCellValue(),
								cell.getCellStyle().getDataFormat(),
								cell.getCellStyle().getDataFormatString());
				case STRING -> cell.getStringCellValue();
				case BOOLEAN -> cell.getBooleanCellValue() ? "VERDADERO" : "FALSO";
				case ERROR -> errorDeExcel(cell);
				default -> "";
			};
		}
		if (cell.getCellType() == CellType.NUMERIC && esFormatoGeneral(cell)) {
			return numeroGeneral(cell.getNumericCellValue(), formatter.formatCellValue(cell));
		}
		return formatter.formatCellValue(cell);
	}

	private static boolean esFormatoGeneral(Cell cell) {
		String formato = cell.getCellStyle().getDataFormatString();
		return cell.getCellStyle().getDataFormat() == 0 || formato == null || "General".equalsIgnoreCase(formato);
	}

	/**
	 * Un entero en formato General, completo. Excel muestra un NIT o una cuenta de 13 cifras como «1,23457E+12» si la
	 * columna es angosta, y así lo devolvía el formateador: el código quedaba irreconocible. Hasta 15 cifras (lo que
	 * Excel guarda con exactitud) se escribe entero; lo demás, como lo formatea Excel.
	 */
	private static String numeroGeneral(double valor, String comoLoFormatea) {
		if (valor == Math.rint(valor) && Math.abs(valor) < 1e15) {
			return BigDecimal.valueOf(valor).toBigInteger().toString();
		}
		return comoLoFormatea;
	}

	private static boolean esNumerica(Cell cell) {
		return cell != null
				&& (cell.getCellType() == CellType.NUMERIC
						|| (cell.getCellType() == CellType.FORMULA && !sinResultado(cell)
								&& cell.getCachedFormulaResultType() == CellType.NUMERIC));
	}

	/**
	 * El número de registro, entero y hasta 18 cifras. {@code null} si no lo es: un {@code (int)} del valor de la celda
	 * cortaba los decimales en silencio y convertía un N° de factura de 11 cifras en 2147483647.
	 */
	private Long parsearEntero(String texto, Cell cell) {
		BigDecimal valor = esNumerica(cell) ? BigDecimal.valueOf(cell.getNumericCellValue()) : MontoExcel.interpretar(texto);
		if (valor == null || valor.signum() < 0) {
			return null;
		}
		try {
			return valor.stripTrailingZeros().longValueExact();
		} catch (ArithmeticException ex) {
			return null; // "12,5" no es un número de registro
		}
	}

	/**
	 * Lo más grande que entra en las columnas de montos del muestreo ({@code NUMERIC(16,2)}: catorce cifras enteras).
	 * Revisión del 2026-11-29 (#9): un saldo o una suma más grande daba «numeric field overflow» al guardar, un 500.
	 */
	static final BigDecimal MAXIMO_MONTO = new BigDecimal("99999999999999.99");

	/** La suma de los saldos de la población, o un aviso si no entra en la base. */
	public static BigDecimal sumarSaldos(List<FilaPoblacionDto> filas) {
		BigDecimal total =
				filas.stream().map(FilaPoblacionDto::saldo).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
		if (total.abs().compareTo(MAXIMO_MONTO) > 0) {
			throw new ArchivoInvalidoException("La suma de los saldos supera el máximo que admite el sistema "
					+ "(99.999.999.999.999,99): revisa que la columna del saldo sea la de los importes.");
		}
		return total;
	}

	/** El saldo de la celda; {@code null} (saldo ilegible, se avisa con su fila) si no es un monto o no entra en la base. */
	private BigDecimal parsearDecimal(String texto, Cell cell) {
		BigDecimal valor = esNumerica(cell)
				? BigDecimal.valueOf(cell.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP)
				: MontoExcel.interpretar(texto);
		return valor == null || valor.abs().compareTo(MAXIMO_MONTO) > 0 ? null : valor;
	}

	private String valorONull(String texto) {
		return texto.isBlank() ? null : texto;
	}
}
