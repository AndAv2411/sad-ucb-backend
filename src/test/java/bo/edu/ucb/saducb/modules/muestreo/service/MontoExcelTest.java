package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Montos escritos como texto en un Excel de población. Sin Spring: es una función pura. */
class MontoExcelTest {

	private static BigDecimal bd(String valor) {
		return new BigDecimal(valor);
	}

	// El defecto que motivó la clase: antes quedaba en 2.18, sin ningún error.
	@Test
	void formatoBolivianoConMilesYDecimales() {
		assertThat(MontoExcel.interpretar("2.181,61")).isEqualByComparingTo(bd("2181.61"));
		assertThat(MontoExcel.interpretar("4.009.500,29")).isEqualByComparingTo(bd("4009500.29"));
		assertThat(MontoExcel.interpretar("120,97")).isEqualByComparingTo(bd("120.97"));
	}

	@Test
	void formatoEstadounidense() {
		assertThat(MontoExcel.interpretar("2,181.61")).isEqualByComparingTo(bd("2181.61"));
		assertThat(MontoExcel.interpretar("4,009,500.29")).isEqualByComparingTo(bd("4009500.29"));
		assertThat(MontoExcel.interpretar("120.97")).isEqualByComparingTo(bd("120.97"));
	}

	@Test
	void sinSeparadores() {
		assertThat(MontoExcel.interpretar("13427")).isEqualByComparingTo(bd("13427.00"));
	}

	// Un separador único con 3 dígitos detrás es de miles: en saldos, que llevan 2 decimales, es lo esperable.
	@Test
	void unSeparadorConTresDigitosEsDeMiles() {
		assertThat(MontoExcel.interpretar("2.181")).isEqualByComparingTo(bd("2181"));
		assertThat(MontoExcel.interpretar("2,181")).isEqualByComparingTo(bd("2181"));
	}

	// El caso real de la planilla de BEBA (fila 381): guion blando + guion tipográfico + espacios. Es un negativo.
	@Test
	void losGuionesDeCualquierTipoIndicanNegativo() {
		assertThat(MontoExcel.interpretar("-­‐              2.181,61")).isEqualByComparingTo(bd("-2181.61"));
		assertThat(MontoExcel.interpretar("-2185.06")).isEqualByComparingTo(bd("-2185.06"));
		assertThat(MontoExcel.interpretar("− 1.257,11")).isEqualByComparingTo(bd("-1257.11"));
		assertThat(MontoExcel.interpretar("1.257,11-")).isEqualByComparingTo(bd("-1257.11"));
	}

	@Test
	void losParentesisIndicanNegativo() {
		assertThat(MontoExcel.interpretar("(2.181,61)")).isEqualByComparingTo(bd("-2181.61"));
	}

	@Test
	void ignoraEspaciosDurosYMoneda() {
		assertThat(MontoExcel.interpretar(" Bs 2.181,61 ")).isEqualByComparingTo(bd("2181.61"));
		assertThat(MontoExcel.interpretar("Bs. 500")).isEqualByComparingTo(bd("500"));
		assertThat(MontoExcel.interpretar("$1,234.50")).isEqualByComparingTo(bd("1234.50"));
	}

	@Test
	void loQueNoEsUnMontoDaNull() {
		assertThat(MontoExcel.interpretar("N/A")).isNull();
		assertThat(MontoExcel.interpretar("")).isNull();
		assertThat(MontoExcel.interpretar("   ")).isNull();
		assertThat(MontoExcel.interpretar("1.2.3,4,5")).isNull();
		assertThat(MontoExcel.interpretar("12abc")).isNull();
		assertThat(MontoExcel.interpretar(null)).isNull();
	}

	// Probado el 2026-10-01 con planillas de facturas en dólares: «US$ 69,559.31» rechazaba el archivo entero.
	@Test
	void reconoceLasMonedasDeUsoComun() {
		assertThat(MontoExcel.interpretar("US$ 69,559.31")).isEqualByComparingTo(bd("69559.31"));
		assertThat(MontoExcel.interpretar("USD 1.234,50")).isEqualByComparingTo(bd("1234.50"));
		assertThat(MontoExcel.interpretar("$us 500")).isEqualByComparingTo(bd("500"));
		assertThat(MontoExcel.interpretar("1.234,50 BOB")).isEqualByComparingTo(bd("1234.50"));
		assertThat(MontoExcel.interpretar("Bs. -1.234,50")).isEqualByComparingTo(bd("-1234.50"));
	}

	// El cero contable: los reportes muestran «-» donde el saldo es cero. Rechazaba el archivo entero.
	@Test
	void unGuionSoloEsElCeroContable() {
		assertThat(MontoExcel.interpretar("-")).isEqualByComparingTo(BigDecimal.ZERO);
		assertThat(MontoExcel.interpretar(" – ")).isEqualByComparingTo(BigDecimal.ZERO);
		assertThat(MontoExcel.interpretar("--")).isEqualByComparingTo(BigDecimal.ZERO);
	}
}
