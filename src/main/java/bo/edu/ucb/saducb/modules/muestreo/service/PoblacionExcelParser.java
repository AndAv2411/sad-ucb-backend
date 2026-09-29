package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaOmitidaDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPreviewDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.HojaExcelDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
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

	/** Lo que devuelve la importación: las filas a guardar y lo que se dejó afuera, para informarlo. */
	public record ResultadoParseo(List<FilaPoblacionDto> filas, List<FilaOmitidaDto> omitidasSinSaldo, List<Integer> filasNoDatos) {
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
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: " + ex.getMessage());
		} catch (ArchivoInvalidoException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			throw new ArchivoInvalidoException("El archivo no es un Excel (.xlsx) válido: " + ex.getMessage());
		}
	}

	/**
	 * {@code filaHeader} es 1-based (tal cual lo ve el usuario en la vista previa); los datos arrancan en la fila
	 * siguiente. {@code colNumeroFila}, {@code colCodigo} y {@code colCliente} pueden ser {@code null}: el Excel no
	 * trae esa columna. {@code colSaldo} es obligatoria: sin saldo no hay muestreo monetario.
	 */
	public ResultadoParseo parsearConMapeo(
			byte[] contenido, Integer hoja, int filaHeader, Integer colNumeroFila, Integer colCodigo, Integer colCliente,
			int colSaldo) {
		try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			Sheet sheet = workbook.getSheetAt(resolverHoja(workbook, hoja));
			DataFormatter formatter = new DataFormatter();
			List<FilaPoblacionDto> filas = new ArrayList<>();
			List<FilaOmitidaDto> sinSaldo = new ArrayList<>();
			List<Integer> noDatos = new ArrayList<>();
			// Sin ninguna columna que identifique al cliente no hay forma de reconocer la fila de totales.
			boolean hayIdentificacion = colNumeroFila != null || colCodigo != null || colCliente != null;

			for (int i = filaHeader; i <= sheet.getLastRowNum(); i++) {
				Row row = sheet.getRow(i);
				if (row == null) {
					continue;
				}
				int numeroFilaExcel = i + 1;
				String numeroFilaTexto = celdaTexto(row, colNumeroFila, formatter);
				String codigoTexto = celdaTexto(row, colCodigo, formatter);
				String clienteTexto = celdaTexto(row, colCliente, formatter);
				String saldoTexto = celdaTexto(row, colSaldo, formatter);

				boolean sinIdentificacion = numeroFilaTexto.isBlank() && codigoTexto.isBlank() && clienteTexto.isBlank();
				if (sinIdentificacion && saldoTexto.isBlank()) {
					continue; // fila vacía
				}
				if (hayIdentificacion && sinIdentificacion) {
					noDatos.add(numeroFilaExcel); // totales, subtotales: tienen saldo pero no son un cliente
					continue;
				}

				Integer numeroFila = colNumeroFila == null
						? Integer.valueOf(numeroFilaExcel)
						: parsearEntero(numeroFilaTexto, row.getCell(colNumeroFila));
				if (numeroFila == null) {
					throw new ArchivoInvalidoException(
							"Fila %d del Excel: la columna de número de registro no es numérica ('%s')"
									.formatted(numeroFilaExcel, numeroFilaTexto));
				}
				if (saldoTexto.isBlank()) {
					sinSaldo.add(new FilaOmitidaDto(numeroFilaExcel, numeroFila, valorONull(clienteTexto)));
					continue;
				}
				BigDecimal saldo = parsearDecimal(saldoTexto, row.getCell(colSaldo));
				if (saldo == null) {
					throw new ArchivoInvalidoException(
							"Fila %d del Excel: la columna de saldo no es numérica ('%s')".formatted(numeroFilaExcel, saldoTexto));
				}
				validarLargo(numeroFilaExcel, "el código", codigoTexto, MAX_CODIGO);
				validarLargo(numeroFilaExcel, "el cliente", clienteTexto, MAX_CLIENTE);
				filas.add(new FilaPoblacionDto(numeroFila, valorONull(codigoTexto), valorONull(clienteTexto), saldo));
			}
			return new ResultadoParseo(filas, sinSaldo, noDatos);
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: " + ex.getMessage());
		} catch (ArchivoInvalidoException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			// Simetría con previsualizar: un ZIP que no es un libro de Excel reventaba acá con una excepción de
			// POI, o sea un 500. La vista previa lo convertía en 400 desde el principio; esto no.
			throw new ArchivoInvalidoException("El archivo no es un Excel (.xlsx) válido: " + ex.getMessage());
		}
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

	private static void validarLargo(int numeroFilaExcel, String campo, String valor, int maximo) {
		if (valor.length() > maximo) {
			throw new ArchivoInvalidoException(
					"Fila %d del Excel: %s tiene %d caracteres y el máximo es %d".formatted(numeroFilaExcel, campo, valor.length(), maximo));
		}
	}

	private String celdaTexto(Row row, Integer columna, DataFormatter formatter) {
		if (columna == null || columna < 0) {
			return "";
		}
		return texto(row.getCell(columna), formatter).trim();
	}

	/**
	 * Lo que se ve en la celda. Una fórmula se lee por el **resultado que Excel dejó guardado**: sin esto, el
	 * {@code DataFormatter} devuelve el texto de la fórmula ("=SUMA(K8:K470)") y un saldo calculado no se podía importar.
	 */
	private String texto(Cell cell, DataFormatter formatter) {
		if (cell == null) {
			return "";
		}
		if (cell.getCellType() == CellType.FORMULA) {
			return switch (cell.getCachedFormulaResultType()) {
				case NUMERIC -> formatter.formatRawCellContents(
						cell.getNumericCellValue(), cell.getCellStyle().getDataFormat(), cell.getCellStyle().getDataFormatString());
				case STRING -> cell.getStringCellValue();
				case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
				default -> "";
			};
		}
		return formatter.formatCellValue(cell);
	}

	private static boolean esNumerica(Cell cell) {
		return cell != null
				&& (cell.getCellType() == CellType.NUMERIC
						|| (cell.getCellType() == CellType.FORMULA && cell.getCachedFormulaResultType() == CellType.NUMERIC));
	}

	private Integer parsearEntero(String texto, Cell cell) {
		if (esNumerica(cell)) {
			return (int) cell.getNumericCellValue();
		}
		BigDecimal valor = MontoExcel.interpretar(texto);
		if (valor == null || valor.signum() < 0) {
			return null;
		}
		try {
			return valor.intValueExact();
		} catch (ArithmeticException ex) {
			return null; // "12,5" no es un número de registro
		}
	}

	private BigDecimal parsearDecimal(String texto, Cell cell) {
		if (esNumerica(cell)) {
			return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP);
		}
		return MontoExcel.interpretar(texto);
	}

	private String valorONull(String texto) {
		return texto.isBlank() ? null : texto;
	}
}
