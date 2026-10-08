package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.function.Consumer;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * Lo que salió de pasar una batería de planillas difíciles por la importación de la 4.2 (2026-10-08): fórmulas sin
 * resultado guardado, errores de Excel, notas al pie, importes escritos como texto y booleanos.
 */
class PoblacionExcelParserBateriaTest {

	private final PoblacionExcelParser parser = new PoblacionExcelParser();

	/** N°, Código, Cliente, Saldo en la fila 1, cinco registros debajo; {@code ajuste} toca el libro antes de guardar. */
	private static byte[] libro(Consumer<XSSFWorkbook> ajuste) throws Exception {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet hoja = wb.createSheet("Datos");
			Row cab = hoja.createRow(0);
			String[] titulos = {"N°", "Código", "Cliente", "Saldo"};
			for (int c = 0; c < titulos.length; c++) {
				cab.createCell(c).setCellValue(titulos[c]);
			}
			for (int i = 1; i <= 5; i++) {
				Row r = hoja.createRow(i);
				r.createCell(0).setCellValue(i);
				r.createCell(1).setCellValue("C" + i);
				r.createCell(2).setCellValue("Cliente " + i);
				r.createCell(3).setCellValue(100 * i);
			}
			ajuste.accept(wb);
			wb.write(out);
			return out.toByteArray();
		}
	}

	private PoblacionExcelParser.ResultadoParseo importar(byte[] xlsx) {
		return parser.parsearConMapeo(xlsx, null, 1, 0, 1, 2, 3);
	}

	private static Cell celda(XSSFWorkbook wb, int fila, int columna) {
		Row r = wb.getSheetAt(0).getRow(fila);
		return r.getCell(columna) == null ? r.createCell(columna) : r.getCell(columna);
	}

	/** Una celda nueva, sin valor anterior: si no, POI conserva el valor viejo como resultado de la fórmula. */
	private static Cell celdaNueva(XSSFWorkbook wb, int fila, int columna) {
		Row r = wb.getSheetAt(0).getRow(fila);
		if (r.getCell(columna) != null) {
			r.removeCell(r.getCell(columna));
		}
		return r.createCell(columna);
	}

	// Un libro generado por un programa guarda la fórmula pero no su resultado: se leía como 0, sin aviso.
	@Test
	void unaFormulaSinResultadoEnElSaldoSeRechazaConSuFila() throws Exception {
		byte[] xlsx = libro(wb -> celdaNueva(wb, 3, 3).setCellFormula("100*3"));
		assertThatThrownBy(() -> importar(xlsx))
				.isInstanceOf(ArchivoInvalidoException.class)
				.hasMessageContaining("Fila 4")
				.hasMessageContaining("fórmula sin resultado guardado");
	}

	@Test
	void unaFormulaSinResultadoEnOtraColumnaQuedaVacia() throws Exception {
		byte[] xlsx = libro(wb -> celdaNueva(wb, 2, 2).setCellFormula("\"Cli\"&\"ente\""));
		FilaPoblacionDto f = importar(xlsx).filas().get(1);
		assertThat(f.cliente()).isNull();
		assertThat(f.datos().get(2)).isNull();
		assertThat(f.saldo()).isEqualByComparingTo("200");
	}

	// Un error guardado como resultado de una fórmula se leía como celda vacía: el registro entraba sin saldo.
	@Test
	void unErrorDeExcelEnElSaldoSeRechazaDiciendoCual() throws Exception {
		byte[] calculado = libro(wb -> {
			Cell c = celda(wb, 2, 3);
			c.setCellFormula("1/0");
			wb.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(c);
		});
		assertThatThrownBy(() -> importar(calculado)).hasMessageContaining("Fila 3").hasMessageContaining("#DIV/0!");

		byte[] escrito = libro(wb -> celda(wb, 4, 3).setCellErrorValue(FormulaError.NA.getCode()));
		assertThatThrownBy(() -> importar(escrito)).hasMessageContaining("Fila 5").hasMessageContaining("#N/A");
	}

	// Las notas y firmas al pie rechazaban el archivo entero («Elaborado por» en la columna del número) o entraban como
	// un registro más («Montos en bolivianos» en la descripción).
	@Test
	void lasNotasAlPieSeSaltanYSeAvisan() throws Exception {
		byte[] xlsx = libro(wb -> {
			Sheet h = wb.getSheetAt(0);
			h.createRow(7).createCell(0).setCellValue("Elaborado por: Juan Pérez");
			h.createRow(8).createCell(2).setCellValue("Montos expresados en bolivianos");
		});
		PoblacionExcelParser.ResultadoParseo r = importar(xlsx);
		assertThat(r.filas()).hasSize(5);
		assertThat(r.filasNotas()).containsExactly(8, 9);
	}

	// Un código sin espacios donde va el número no es una nota: es una columna mal elegida, y se explica.
	@Test
	void unCodigoEnLaColumnaDelNumeroNoSeConfundeConUnaNota() throws Exception {
		byte[] xlsx = libro(wb -> wb.getSheetAt(0).createRow(6).createCell(0).setCellValue("F-001"));
		assertThatThrownBy(() -> importar(xlsx)).hasMessageContaining("elígela como código");
	}

	// Un saldo escrito como texto quedaba como texto en la fila: su columna se ordenaba alfabéticamente y no se sumaba.
	@Test
	void elImporteEscritoComoTextoQuedaComoNumeroEnLaFila() throws Exception {
		byte[] xlsx = libro(wb -> celda(wb, 1, 3).setCellValue("2.181,61"));
		PoblacionExcelParser.ResultadoParseo r = importar(xlsx);
		assertThat(r.filas().get(0).datos().get(3)).isInstanceOf(BigDecimal.class);
		assertThat((BigDecimal) r.filas().get(0).datos().get(3)).isEqualByComparingTo("2181.61");
		assertThat(FiltrosDePoblacion.columnasNumericas(r.columnas(), r.filas().stream().map(FilaPoblacionDto::datos).toList()))
				.containsExactly(true, false, false, true);
	}

	@Test
	void losBooleanosSeLeenEnCastellano() throws Exception {
		byte[] xlsx = libro(wb -> celda(wb, 1, 1).setCellValue(true));
		assertThat(importar(xlsx).filas().get(0).codigo()).isEqualTo("VERDADERO");
	}

}
