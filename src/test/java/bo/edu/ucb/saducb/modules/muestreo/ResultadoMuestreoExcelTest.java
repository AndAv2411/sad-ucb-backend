package bo.edu.ucb.saducb.modules.muestreo;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.service.ResultadoMuestreoExcel;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

/**
 * El Excel del resultado, sin base de datos: los casos que la pantalla no muestra pero que el papel de trabajo tiene que
 * resolver bien.
 */
class ResultadoMuestreoExcelTest {

	private static final ResultadoMuestreoExcel.Contexto CONTEXTO = new ResultadoMuestreoExcel.Contexto(
			"Auditoría Industrias Altiplano",
			"Industrias Altiplano S.A.",
			"2026-1",
			"Bs",
			"En proceso",
			new ResultadoMuestreoExcel.Firma("Ana Pérez", OffsetDateTime.parse("2026-09-30T14:00:00Z")),
			new ResultadoMuestreoExcel.Firma(null, null),
			new ResultadoMuestreoExcel.Firma(null, null));

	private static Muestreo muestreo(long semilla, boolean duplicados) {
		Muestreo m = new Muestreo();
		m.setNombre("Cuentas por cobrar");
		m.setPoblacionNombre("Cartera al 31/12");
		m.setTotalRegistrosPoblacion(4);
		m.setTotalMontoPoblacion(new BigDecimal("600.00"));
		m.setTamanoMuestra(3);
		m.setSemilla(semilla);
		m.setPermitirDuplicados(duplicados);
		m.setEjecutadoEn(OffsetDateTime.parse("2026-09-30T15:30:00Z"));
		return m;
	}

	private static List<PoblacionElemento> poblacion() {
		List<PoblacionElemento> p = new ArrayList<>();
		p.add(new PoblacionElemento(1L, 1, 10L, "C1", "Cliente uno", new BigDecimal("100.00")));
		p.add(new PoblacionElemento(1L, 2, 11L, "C2", "Cliente dos", null));
		p.add(new PoblacionElemento(1L, 3, 12L, "C3", "Cliente tres", new BigDecimal("200.00")));
		p.add(new PoblacionElemento(1L, 4, 13L, "C4", "Cliente cuatro", new BigDecimal("300.00")));
		return p;
	}

	private static XSSFWorkbook abrir(byte[] xlsx) throws Exception {
		return new XSSFWorkbook(new ByteArrayInputStream(xlsx));
	}

	private static int filaQueEmpiezaCon(Sheet hoja, String texto) {
		for (Row r : hoja) {
			Cell c = r.getCell(0);
			if (c != null && c.getCellType() == CellType.STRING && c.getStringCellValue().equals(texto)) {
				return r.getRowNum();
			}
		}
		throw new AssertionError("No hay una fila que empiece con «" + texto + "»");
	}

	// Excel guarda los números con 15 cifras: una semilla de 16 como número se redondearía, y la anotada dejaría de
	// reproducir la muestra. Va como texto, entera.
	@Test
	void laSemillaVaComoTextoExactoAunqueTengaMasDe15Cifras() throws Exception {
		long semilla = 9_007_199_254_740_991L;
		List<PoblacionElemento> pob = poblacion();
		byte[] xlsx = ResultadoMuestreoExcel.generar(
				CONTEXTO, muestreo(semilla, false), List.of(new MuestreoElemento(1L, TipoMuestreoElemento.ALEATORIO, pob.get(0))),
				pob, OffsetDateTime.now());

		try (XSSFWorkbook libro = abrir(xlsx)) {
			Sheet hoja = libro.getSheet("Muestra");
			Cell valor = hoja.getRow(filaQueEmpiezaCon(hoja, "Semilla")).getCell(2);
			assertThat(valor.getCellType()).isEqualTo(CellType.STRING);
			assertThat(valor.getStringCellValue()).isEqualTo("9007199254740991");
		}
	}

	// Con duplicados, un registro puede salir más de una vez: en la muestra aparece cada vez, y en la población se dice
	// cuántas. Un registro sin saldo deja la celda vacía (no un cero), y el total suma lo que hay.
	@Test
	void conDuplicadosLaPoblacionDiceCuantasVecesSalioYElTotalSumaLoQueHay() throws Exception {
		List<PoblacionElemento> pob = poblacion();
		List<MuestreoElemento> muestra = List.of(
				new MuestreoElemento(1L, TipoMuestreoElemento.PARTIDA_ESPECIFICA, pob.get(3)),
				new MuestreoElemento(1L, TipoMuestreoElemento.ALEATORIO, pob.get(1)),
				new MuestreoElemento(1L, TipoMuestreoElemento.ALEATORIO, pob.get(2)),
				new MuestreoElemento(1L, TipoMuestreoElemento.ALEATORIO, pob.get(2)));
		byte[] xlsx = ResultadoMuestreoExcel.generar(CONTEXTO, muestreo(42, true), muestra, pob, OffsetDateTime.now());

		try (XSSFWorkbook libro = abrir(xlsx)) {
			Sheet hoja = libro.getSheet("Muestra");
			int cabecera = filaQueEmpiezaCon(hoja, "N°");
			assertThat(hoja.getRow(cabecera).getCell(6).getStringCellValue()).isEqualTo("Saldo (Bs)");
			// 4 filas: la específica y los tres sorteos (el registro 3, dos veces).
			assertThat(hoja.getRow(cabecera + 1).getCell(1).getStringCellValue()).isEqualTo("Partida específica");
			assertThat(hoja.getRow(cabecera + 2).getCell(6).getCellType()).isEqualTo(CellType.BLANK);
			Cell total = hoja.getRow(cabecera + 5).getCell(6);
			assertThat(total.getCellType()).isEqualTo(CellType.FORMULA);
			assertThat(total.getCellFormula()).isEqualTo("SUM(G" + (cabecera + 2) + ":G" + (cabecera + 5) + ")");
			assertThat(total.getNumericCellValue()).isEqualTo(300.0 + 200.0 + 200.0);

			Sheet poblacion = libro.getSheet("Población");
			assertThat(poblacion.getRow(1).getCell(5).getStringCellValue()).isEmpty();
			assertThat(poblacion.getRow(2).getCell(5).getStringCellValue()).isEqualTo("Sorteado");
			assertThat(poblacion.getRow(3).getCell(5).getStringCellValue()).isEqualTo("Sorteado (2 veces)");
			assertThat(poblacion.getRow(4).getCell(5).getStringCellValue()).isEqualTo("Partida específica");
			assertThat(poblacion.getRow(5).getCell(4).getNumericCellValue()).isEqualTo(600.0);
		}
	}

	// El encabezado dice de qué proyecto es y en qué estado está la sub-fase, con sus firmas.
	@Test
	void elEncabezadoLlevaElProyectoYLasFirmasDeLaSubFase() throws Exception {
		List<PoblacionElemento> pob = poblacion();
		byte[] xlsx = ResultadoMuestreoExcel.generar(
				CONTEXTO, muestreo(7, false), List.of(new MuestreoElemento(1L, TipoMuestreoElemento.ALEATORIO, pob.get(0))),
				pob, OffsetDateTime.now());

		try (XSSFWorkbook libro = abrir(xlsx)) {
			Sheet hoja = libro.getSheet("Muestra");
			assertThat(hoja.getRow(0).getCell(0).getStringCellValue()).isEqualTo("Muestreo de auditoría — Cuentas por cobrar");
			assertThat(hoja.getRow(1).getCell(0).getStringCellValue())
					.isEqualTo("Auditoría Industrias Altiplano · Industrias Altiplano S.A. · Gestión 2026-1");
			assertThat(hoja.getRow(filaQueEmpiezaCon(hoja, "Elaborado")).getCell(2).getStringCellValue())
					.isEqualTo("Ana Pérez (30/09/2026 10:00)");
			assertThat(hoja.getRow(filaQueEmpiezaCon(hoja, "Aprobado")).getCell(2).getStringCellValue()).isEqualTo("pendiente");
			assertThat(hoja.getRow(filaQueEmpiezaCon(hoja, "Población")).getCell(2).getStringCellValue())
					.isEqualTo("Cartera al 31/12 — 4 registros, Bs 600,00");
			Sheet ficha = libro.getSheet("Ficha de la prueba");
			assertThat(ficha.getRow(filaQueEmpiezaCon(ficha, "Justificación")).getCell(1).getStringCellValue())
					.isEqualTo("(sin completar)");
		}
	}
}
