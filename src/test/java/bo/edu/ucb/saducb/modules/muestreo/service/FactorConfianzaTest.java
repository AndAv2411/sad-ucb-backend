package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** El factor de confianza escrito por el auditor. Sin Spring: es una función pura. */
class FactorConfianzaTest {

	@Test
	void numeroSimpleConPuntoOComa() {
		assertThat(FactorConfianza.interpretar("3")).isEqualByComparingTo(new BigDecimal("3"));
		assertThat(FactorConfianza.interpretar("3.0")).isEqualByComparingTo(new BigDecimal("3"));
		assertThat(FactorConfianza.interpretar("3,0")).isEqualByComparingTo(new BigDecimal("3"));
		assertThat(FactorConfianza.interpretar(" 4,61 ")).isEqualByComparingTo(new BigDecimal("4.61"));
	}

	// Lo que el código ya documentaba que el auditor escribe, y que antes recién fallaba al ejecutar.
	@Test
	void tomaElNumeroDelComienzoAunqueTengaNotas() {
		assertThat(FactorConfianza.interpretar("2,31 (90 %)")).isEqualByComparingTo(new BigDecimal("2.31"));
		assertThat(FactorConfianza.interpretar("3 - 95% de confianza")).isEqualByComparingTo(new BigDecimal("3"));
	}

	// Poner el porcentaje en vez del factor daba una muestra absurda sin ningún error.
	@Test
	void rechazaElPorcentajeEnVezDelFactor() {
		assertThatThrownBy(() -> FactorConfianza.interpretar("95"))
				.isInstanceOf(MuestreoConfiguracionInvalidaException.class)
				.hasMessageContaining("es el factor, no el porcentaje")
				.hasMessageContaining("es 3");
		assertThatThrownBy(() -> FactorConfianza.interpretar("0,95")).isInstanceOf(MuestreoConfiguracionInvalidaException.class);
		assertThatThrownBy(() -> FactorConfianza.interpretar("95%")).isInstanceOf(MuestreoConfiguracionInvalidaException.class);
	}

	@Test
	void loQueNoEmpiezaConUnNumero() {
		assertThatThrownBy(() -> FactorConfianza.interpretar("abc")).isInstanceOf(MuestreoConfiguracionInvalidaException.class);
		assertThatThrownBy(() -> FactorConfianza.interpretar("(95 %) 3")).isInstanceOf(MuestreoConfiguracionInvalidaException.class);
		assertThatThrownBy(() -> FactorConfianza.interpretar(null)).isInstanceOf(MuestreoConfiguracionInvalidaException.class);
	}
}
