package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * Poblaciones de cualquier tipo (2026-10-01). Cada caso salió de pasar planillas reales de auditoría —inventario,
 * facturas, activos fijos, nómina, contratos, reportes contables— por el muestreo: o se rechazaban enteras por un
 * detalle, o se importaban mal sin avisar.
 */
class PoblacionExcelParserCompatibilidadTest {

	private final PoblacionExcelParser parser = new PoblacionExcelParser();

	/** Un libro con encabezado en la fila 1 y las filas dadas debajo; {@code ajuste} toca la hoja antes de guardar. */
	private static byte[] libro(List<String> encabezado, List<Object[]> filas, Consumer<Sheet> ajuste) throws Exception {
		try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet hoja = wb.createSheet("Datos");
			Row cab = hoja.createRow(0);
			for (int c = 0; c < encabezado.size(); c++) {
				cab.createCell(c).setCellValue(encabezado.get(c));
			}
			CellStyle fecha = wb.createCellStyle();
			fecha.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy"));
			for (int i = 0; i < filas.size(); i++) {
				Row r = hoja.createRow(i + 1);
				Object[] f = filas.get(i);
				for (int c = 0; c < f.length; c++) {
					if (f[c] == null) {
						continue;
					}
					if (f[c] instanceof Number n) {
						r.createCell(c).setCellValue(n.doubleValue());
					} else if (f[c] instanceof LocalDate d) {
						r.createCell(c).setCellValue(d);
						r.getCell(c).setCellStyle(fecha);
					} else {
						r.createCell(c).setCellValue(f[c].toString());
					}
				}
			}
			ajuste.accept(hoja);
			wb.write(out);
			return out.toByteArray();
		}
	}

	private static byte[] libro(List<String> encabezado, List<Object[]> filas) throws Exception {
		return libro(encabezado, filas, h -> {});
	}

	// Un NIT o una cuenta bancaria de 13 cifras, en formato General, salía «1,23457E+12»: el código, irreconocible.
	@Test
	void unNumeroLargoEnFormatoGeneralSeLeeEntero() throws Exception {
		byte[] xlsx = libro(List.of("NIT", "Cliente", "Saldo"), List.<Object[]>of(new Object[] {1_234_567_890_123L, "Ana", 100}));

		FilaPoblacionDto f = parser.parsearConMapeo(xlsx, null, 1, null, 0, 1, 2).filas().get(0);

		assertThat(f.codigo()).isEqualTo("1234567890123");
	}

	// Un N° de factura de 11 cifras como número de registro se guardaba como 2147483647, todos iguales.
	@Test
	void elNumeroDeRegistroAdmiteNumerosGrandes() throws Exception {
		byte[] xlsx = libro(List.of("Factura", "Cliente"),
				List.<Object[]>of(new Object[] {10_000_000_001L, "Ana"}, new Object[] {10_000_000_002L, "Luis"}));

		List<FilaPoblacionDto> filas = parser.parsearConMapeo(xlsx, null, 1, 0, null, 1, null).filas();

		assertThat(filas).extracting(FilaPoblacionDto::numeroFila).containsExactly(10_000_000_001L, 10_000_000_002L);
	}

	// Un número de registro con decimales ya no se corta en silencio: se rechaza diciendo qué hacer.
	@Test
	void unNumeroDeRegistroConDecimalesSeRechazaConUnaSalida() throws Exception {
		byte[] xlsx = libro(List.of("N°", "Cliente"), List.<Object[]>of(new Object[] {12.5, "Ana"}));

		assertThatThrownBy(() -> parser.parsearConMapeo(xlsx, null, 1, 0, null, 1, null))
				.isInstanceOf(ArchivoInvalidoException.class)
				.hasMessageContaining("elígela como código");
	}

	// Las filas de total con rótulo entraban como un registro más y duplicaban el total de la población.
	@Test
	void lasFilasDeTotalConRotuloSeSaltanYSeAvisan() throws Exception {
		byte[] xlsx = libro(List.of("Código", "Descripción", "Valor"), List.<Object[]>of(
				new Object[] {"INV-1", "Tornillos", 100},
				new Object[] {null, "Subtotal ferretería", 100},
				new Object[] {"C-9", "Total Distribuidora S.A.", 50},
				new Object[] {"TOTAL", null, 150},
				new Object[] {null, "TOTAL INVENTARIO", 150}));

		PoblacionExcelParser.ResultadoParseo r = parser.parsearConMapeo(xlsx, null, 1, null, 0, 1, 2);

		// Un cliente que se llama «Total…» pero tiene su código, sí es un registro.
		assertThat(r.filas()).extracting(FilaPoblacionDto::codigo).containsExactly("INV-1", "C-9");
		assertThat(r.filasTotales()).containsExactly(3, 5, 6);
	}

	// Una descripción más larga que su columna ya no rechaza el archivo: se recorta, se avisa y la fila completa queda.
	@Test
	void unaDescripcionLargaSeRecortaYQuedaEnteraEnLaFila() throws Exception {
		String larga = "Equipo de computación portátil con accesorios y garantía extendida. ".repeat(5);
		byte[] xlsx = libro(List.of("Código", "Descripción"), List.<Object[]>of(new Object[] {"AF-1", larga}));

		PoblacionExcelParser.ResultadoParseo r = parser.parsearConMapeo(xlsx, null, 1, null, 0, 1, null);

		FilaPoblacionDto f = r.filas().get(0);
		assertThat(f.cliente()).hasSize(PoblacionExcelParser.MAX_CLIENTE).endsWith("…");
		assertThat(f.datos().get(1)).isEqualTo(larga.strip());
		assertThat(r.valoresRecortados()).isEqualTo(1);
	}

	// Un cliente combinado para sus tres facturas: las dos últimas se tomaban por subtotales y se perdían. El importe
	// combinado no se completa: se sumaría tres veces.
	@Test
	void lasCeldasCombinadasHaciaAbajoSeCompletanSalvoElImporte() throws Exception {
		byte[] xlsx = libro(List.of("Cliente", "Factura", "Saldo"), List.<Object[]>of(
				new Object[] {"Ana", "F-1", 300},
				new Object[] {null, "F-2", null},
				new Object[] {null, "F-3", null}), hoja -> {
					hoja.addMergedRegion(new CellRangeAddress(1, 3, 0, 0));
					hoja.addMergedRegion(new CellRangeAddress(1, 3, 2, 2));
				});

		PoblacionExcelParser.ResultadoParseo r = parser.parsearConMapeo(xlsx, null, 1, null, null, 0, 2);

		assertThat(r.filas()).extracting(FilaPoblacionDto::cliente).containsExactly("Ana", "Ana", "Ana");
		assertThat(r.filas()).extracting(FilaPoblacionDto::saldo)
				.containsExactly(new BigDecimal("300.00"), null, null);
		assertThat(r.filasNoDatos()).isEmpty();
		assertThat(r.celdasCompletadas()).isEqualTo(2);
	}

	// Las filas ocultas se importan, pero se dice cuáles: alguien pudo haberlas ocultado a propósito.
	@Test
	void lasFilasOcultasSeImportanYSeAvisan() throws Exception {
		byte[] xlsx = libro(List.of("Código", "Saldo"),
				List.<Object[]>of(new Object[] {"A", 1}, new Object[] {"B", 2}, new Object[] {"C", 3}),
				hoja -> hoja.getRow(2).setZeroHeight(true));

		PoblacionExcelParser.ResultadoParseo r = parser.parsearConMapeo(xlsx, null, 1, null, 0, null, 1);

		assertThat(r.filas()).hasSize(3);
		assertThat(r.filasOcultas()).containsExactly(3);
	}

	// La fila completa, con los nombres del encabezado: números como números, fechas como se ven, vacías como null. Una
	// columna sin nombre se llama por su letra.
	@Test
	void seGuardaLaFilaCompletaConLosNombresDeLasColumnas() throws Exception {
		byte[] xlsx = libro(List.of("Código", "Descripción", "", "Cantidad", "Costo unitario"), List.<Object[]>of(
				new Object[] {"INV-1", "Tornillos", null, 12, 2.5},
				new Object[] {"INV-2", "Tuercas", LocalDate.of(2025, 3, 31), 7, 1}));

		PoblacionExcelParser.ResultadoParseo r = parser.parsearConMapeo(xlsx, null, 1, null, 0, 1, null);

		assertThat(r.columnas()).containsExactly("Código", "Descripción", "Columna C", "Cantidad", "Costo unitario");
		assertThat(r.filas().get(0).datos())
				.containsExactly("INV-1", "Tornillos", null, new BigDecimal("12"), new BigDecimal("2.5"));
		assertThat(r.filas().get(1).datos().get(2)).isEqualTo("31/03/2025");
	}
}
