package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * El modelo de muestreo de la NIA 530. Test unitario puro: son cuentas, no hace falta levantar nada.
 *
 * <p>El caso que manda es {@link #elFactorReproduceLaTablaPublicada}: el sistema calcula lo mismo que el auditor
 * habría copiado de la tabla impresa del AICPA. Si ese test se cae, el número que muestra la pantalla dejó de ser
 * defendible ante el tribunal, por más que el resto del módulo siga funcionando.
 */
class ModeloMuestreoMumTest {

	/**
	 * Los nueve valores publicados de la tabla de factores de confiabilidad, con cero incorrecciones esperadas. Salen
	 * de {@code -ln(RAI)} redondeado hacia arriba a dos decimales; están pinchados acá uno por uno porque son el
	 * puente entre el código y la literatura: no se tocan sin una fuente que diga otra cosa.
	 */
	@ParameterizedTest
	@CsvSource({
		"0.01, 4.61",
		"0.05, 3.00",
		"0.10, 2.31",
		"0.15, 1.90",
		"0.20, 1.61",
		"0.25, 1.39",
		"0.30, 1.21",
		"0.37, 1.00",
		"0.50, 0.70"
	})
	@DisplayName("El factor de confiabilidad reproduce la tabla publicada del AICPA")
	void elFactorReproduceLaTablaPublicada(String riesgo, String factorEsperado) {
		assertThat(ModeloMuestreoMum.factorConfiabilidad(new BigDecimal(riesgo)))
				.isEqualByComparingTo(new BigDecimal(factorEsperado));
	}

	/**
	 * Las seis combinaciones posibles del cuestionario, con el factor que sale de cada una. Es la tabla que el
	 * auditor tenía que armar en la cabeza antes: cuanto más alto el riesgo de incorrección material y menos
	 * evidencia haya por otro lado, más grande el factor y más grande la muestra.
	 */
	@ParameterizedTest
	@CsvSource({
		"ALTO,     false, 0.0500, 3.00",
		"ALTO,     true,  0.1000, 2.31",
		"MODERADO, false, 0.0833, 2.49",
		"MODERADO, true,  0.1667, 1.80",
		"BAJO,     false, 0.1667, 1.80",
		"BAJO,     true,  0.3333, 1.10"
	})
	@DisplayName("El riesgo de aceptación incorrecta sale del modelo de riesgo de auditoría")
	void elRiesgoSaleDelModeloDeRiesgo(String riesgo, boolean otros, String raiEsperado, String factorEsperado) {
		BigDecimal rai = ModeloMuestreoMum.riesgoAceptacionIncorrecta(RiesgoIncorreccionMaterial.valueOf(riesgo), otros);

		assertThat(rai).isEqualByComparingTo(new BigDecimal(raiEsperado));
		assertThat(ModeloMuestreoMum.factorConfiabilidad(rai)).isEqualByComparingTo(new BigDecimal(factorEsperado));
	}

	/** Un RAI que no cae justo en la tabla toma el tramo de abajo, que da el factor de expansión más grande. */
	@Test
	void elFactorDeExpansionTomaElTramoConservador() {
		assertThat(ModeloMuestreoMum.factorExpansion(new BigDecimal("0.0500"))).isEqualByComparingTo("1.60");
		assertThat(ModeloMuestreoMum.factorExpansion(new BigDecimal("0.0833"))).isEqualByComparingTo("1.60");
		assertThat(ModeloMuestreoMum.factorExpansion(new BigDecimal("0.1667"))).isEqualByComparingTo("1.40");
		assertThat(ModeloMuestreoMum.factorExpansion(new BigDecimal("0.3333"))).isEqualByComparingTo("1.20");
	}

	/**
	 * Sin incorrección esperada, el intervalo es la materialidad de ejecución sobre el factor: exactamente la fórmula
	 * que el módulo usaba antes de este cambio. Lo nuevo la generaliza, no la contradice.
	 */
	@Test
	void sinIncorreccionEsperadaEsLaFormulaDeSiempre() {
		ModeloMuestreoMum.Calculo calculo = ModeloMuestreoMum.calcular(
				new BigDecimal("9000.00"), new BigDecimal("900.00"), null, RiesgoIncorreccionMaterial.ALTO, false);

		assertThat(calculo.factorConfiabilidad()).isEqualByComparingTo("3.00");
		assertThat(calculo.incorreccionEsperadaAjustada()).isEqualByComparingTo("0.00");
		assertThat(calculo.intervalo()).isEqualByComparingTo("300.00");
		assertThat(calculo.tamanoMuestra()).isEqualTo(30);
	}

	/** Esperar incorrecciones achica el intervalo —y agranda la muestra— por el factor de expansión, no en crudo. */
	@Test
	void laIncorreccionEsperadaEntraAmpliadaPorElFactorDeExpansion() {
		ModeloMuestreoMum.Calculo calculo = ModeloMuestreoMum.calcular(
				new BigDecimal("8400.00"),
				new BigDecimal("1000.00"),
				new BigDecimal("100.00"),
				RiesgoIncorreccionMaterial.ALTO,
				false);

		// 100 x 1,60 = 160 de incorrección ampliada; (1000 - 160) / 3,00 = 280 de intervalo.
		assertThat(calculo.factorExpansion()).isEqualByComparingTo("1.60");
		assertThat(calculo.incorreccionEsperadaAjustada()).isEqualByComparingTo("160.00");
		assertThat(calculo.intervalo()).isEqualByComparingTo("280.00");
		assertThat(calculo.tamanoMuestra()).isEqualTo(30);
	}

	/** Confiar en otros procedimientos sustantivos baja el factor, y con él el tamaño de la muestra. */
	@Test
	void otrosProcedimientosSustantivosAchicanLaMuestra() {
		ModeloMuestreoMum.Calculo solo = ModeloMuestreoMum.calcular(
				new BigDecimal("9000.00"), new BigDecimal("900.00"), null, RiesgoIncorreccionMaterial.ALTO, false);
		ModeloMuestreoMum.Calculo acompanado = ModeloMuestreoMum.calcular(
				new BigDecimal("9000.00"), new BigDecimal("900.00"), null, RiesgoIncorreccionMaterial.ALTO, true);

		assertThat(acompanado.factorConfiabilidad()).isLessThan(solo.factorConfiabilidad());
		assertThat(acompanado.tamanoMuestra()).isLessThan(solo.tamanoMuestra());
	}

	/**
	 * Si lo que se espera encontrar mal, ampliado, llega a la materialidad de ejecución, no hay muestra que alcance:
	 * el sistema lo dice en vez de devolver un intervalo negativo o un tamaño absurdo.
	 */
	@Test
	void unaIncorreccionEsperadaQueSeComeLaMaterialidadSeRechaza() {
		assertThatThrownBy(() -> ModeloMuestreoMum.calcular(
						new BigDecimal("9000.00"),
						new BigDecimal("1000.00"),
						new BigDecimal("700.00"),
						RiesgoIncorreccionMaterial.ALTO,
						false))
				.isInstanceOf(MuestreoConfiguracionInvalidaException.class)
				.hasMessageContaining("1120.00");
	}

	/** Una población sujeta a muestreo vacía —todo marcado como partida específica— no manda a sortear nada. */
	@Test
	void sinPoblacionSujetaAMuestreoElTamanoEsCero() {
		ModeloMuestreoMum.Calculo calculo = ModeloMuestreoMum.calcular(
				BigDecimal.ZERO, new BigDecimal("900.00"), null, RiesgoIncorreccionMaterial.ALTO, false);

		assertThat(calculo.tamanoMuestra()).isZero();
	}

	/**
	 * El caso del papel de trabajo de la cátedra (2026-09-23), una prueba de existencia de cuentas por cobrar.
	 *
	 * <p>Es el test que más vale de esta clase, más incluso que la tabla publicada: ahí el sistema reproduce
	 * literatura en abstracto, y acá reproduce <b>el número que la cátedra usó en un caso concreto</b>. Su papel
	 * contesta "riesgo de incorrección material: Alto", "reducción por pruebas de controles: Ninguna", y escribe a
	 * mano <i>"no hay otras fuentes de reducción del riesgo así que se usará el 95 % o 3,0"</i>. El modelo tiene
	 * que llegar a ese 3,00 <b>sin que nadie lo teclee</b>, y de ahí al intervalo y al tamaño de su hoja: valor
	 * monetario 4.009.500 menos 72.796,91 de partidas específicas, materialidad de ejecución 1.965.926.
	 *
	 * <p>Ojo con la fila "reducción del riesgo por otros procedimientos", que su papel contesta <i>"Limitado"</i>:
	 * el factor que después usa es el de <b>sin</b> reducción, así que el caso se reproduce con
	 * {@code otrosProcedimientosSustantivos = false}. Con {@code true} daría factor 2,31 y muestra de 5.
	 */
	@Test
	@DisplayName("Reproduce el caso del papel de la cátedra: el 95 % y el 3,0 que ahí se escriben a mano")
	void reproduceElCasoDelPapelDeLaCatedra() {
		ModeloMuestreoMum.Calculo calculo = ModeloMuestreoMum.calcular(
				new BigDecimal("3936703.09"), // 4.009.500 − 72.796,91 de partidas específicas
				new BigDecimal("1965926.00"),
				BigDecimal.ZERO, // "Desviaciones esperadas en la muestra: Ninguna"
				RiesgoIncorreccionMaterial.ALTO,
				false);

		assertThat(calculo.riesgoAceptacionIncorrecta()).isEqualByComparingTo(new BigDecimal("0.05")); // el "95 %"
		assertThat(calculo.factorConfiabilidad()).isEqualByComparingTo(new BigDecimal("3.00")); // el "3,0"
		assertThat(calculo.intervalo()).isEqualByComparingTo(new BigDecimal("655308.67"));
		assertThat(calculo.tamanoMuestra()).isEqualTo(7);
	}
}
