package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPreviewDto;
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

/** Parseo de los Excel de población de muestreo (.xlsx únicamente). Sin acceso a base de datos. */
@Component
public class PoblacionExcelParser {

	private static final int MAX_FILAS_PREVIEW = 15;

	public List<FilaPreviewDto> previsualizar(byte[] contenido) {
		try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			Sheet sheet = workbook.getSheetAt(0);
			DataFormatter formatter = new DataFormatter();
			List<FilaPreviewDto> filas = new ArrayList<>();
			int ultimaFila = Math.min(sheet.getLastRowNum(), MAX_FILAS_PREVIEW - 1);
			for (int i = 0; i <= ultimaFila; i++) {
				Row row = sheet.getRow(i);
				if (row == null) {
					continue;
				}
				List<String> celdas = new ArrayList<>();
				for (int c = 0; c < row.getLastCellNum(); c++) {
					Cell cell = row.getCell(c);
					celdas.add(cell == null ? "" : formatter.formatCellValue(cell));
				}
				filas.add(new FilaPreviewDto(i + 1, celdas));
			}
			return filas;
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: " + ex.getMessage());
		} catch (RuntimeException ex) {
			throw new ArchivoInvalidoException("El archivo no es un Excel (.xlsx) válido: " + ex.getMessage());
		}
	}

	/** {@code filaHeader} es 1-based (tal cual lo ve el usuario en la vista previa); los datos arrancan en la fila siguiente. */
	public List<FilaPoblacionDto> parsearConMapeo(
			byte[] contenido, int filaHeader, int colNumeroFila, int colCodigo, int colCliente, int colSaldo) {
		try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			Sheet sheet = workbook.getSheetAt(0);
			DataFormatter formatter = new DataFormatter();
			List<FilaPoblacionDto> filas = new ArrayList<>();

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

				if (numeroFilaTexto.isBlank() && codigoTexto.isBlank() && clienteTexto.isBlank() && saldoTexto.isBlank()) {
					continue;
				}

				Integer numeroFila = parsearEntero(numeroFilaTexto, row.getCell(colNumeroFila));
				if (numeroFila == null) {
					throw new ArchivoInvalidoException(
							"Fila %d del Excel: la columna de número de fila no es numérica ('%s')"
									.formatted(numeroFilaExcel, numeroFilaTexto));
				}
				BigDecimal saldo = parsearDecimal(saldoTexto, row.getCell(colSaldo));
				if (saldo == null) {
					throw new ArchivoInvalidoException(
							"Fila %d del Excel: la columna de saldo no es numérica ('%s')"
									.formatted(numeroFilaExcel, saldoTexto));
				}
				filas.add(new FilaPoblacionDto(numeroFila, valorONull(codigoTexto), valorONull(clienteTexto), saldo));
			}
			return filas;
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo Excel: " + ex.getMessage());
		}
	}

	private String celdaTexto(Row row, int columna, DataFormatter formatter) {
		if (columna < 0) {
			return "";
		}
		Cell cell = row.getCell(columna);
		return cell == null ? "" : formatter.formatCellValue(cell).trim();
	}

	private Integer parsearEntero(String texto, Cell cell) {
		if (cell != null && cell.getCellType() == CellType.NUMERIC) {
			return (int) cell.getNumericCellValue();
		}
		try {
			return Integer.parseInt(texto.replace(",", "").trim());
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private BigDecimal parsearDecimal(String texto, Cell cell) {
		if (cell != null && cell.getCellType() == CellType.NUMERIC) {
			return BigDecimal.valueOf(cell.getNumericCellValue()).setScale(2, RoundingMode.HALF_UP);
		}
		try {
			return new BigDecimal(texto.replace(",", "").trim()).setScale(2, RoundingMode.HALF_UP);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private String valorONull(String texto) {
		return texto.isBlank() ? null : texto;
	}
}
