package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.muestreo.dto.CandidatoRevisionDto;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Las seis reglas aritméticas que reemplazan a la IA en 4.2 (2026-09-24). Test unitario puro: son cuentas.
 *
 * <p>Lo que más vigilan estos tests es que <b>ninguna regla invente un umbral</b>. Las dos que tienen uno lo
 * toman del modelo —el intervalo y la materialidad de ejecución— y, si falta, <b>no se aplican</b> en vez de
 * recurrir a un número de reemplazo. Es la objeción que el usuario hizo dos veces sobre otros números del
 * sistema, y vale igual acá.
 */
class RevisionAritmeticaPoblacionTest {

	private static PoblacionElemento elemento(int fila, String codigo, String cliente, String saldo) {
		PoblacionElemento e = new PoblacionElemento();
		e.setId((long) fila);
		e.setNumeroFila(fila);
		e.setCodigo(codigo);
		e.setCliente(cliente);
		e.setSaldo(saldo == null ? null : new BigDecimal(saldo));
		return e;
	}

	private static List<String> motivosDe(List<CandidatoRevisionDto> candidatos, int fila) {
		return candidatos.stream()
				.filter(c -> c.numeroFila() == fila)
				.findFirst()
				.map(CandidatoRevisionDto::motivos)
				.orElse(List.of());
	}

	/** Una cartera con centavos, como la de la práctica real, para que la regla del redondo tenga sentido. */
	private static List<PoblacionElemento> cartera() {
		return List.of(
				elemento(1, "C001", "Cliente Uno", "120.97"),
				elemento(2, "C002", "Cliente Dos", "2181.61"),
				elemento(3, "C003", "Cliente Tres", "8500.00"),
				elemento(4, "C004", "Cliente Cuatro", "72796.91"),
				elemento(5, "C005", "Cliente Cinco", "-12.27"),
				elemento(6, "C006", "Cliente Seis", "0.00"),
				elemento(7, "C002", "Cliente Dos otra vez", "45.13"));
	}

	@Test
	@DisplayName("Un saldo mayor al intervalo se señala: entraría a la muestra con certeza, no por azar")
	void elSaldoSobreElIntervaloSeSenala() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), new BigDecimal("50000"), null);

		assertThat(motivosDe(c, 4)).contains(RevisionAritmeticaPoblacion.MOTIVO_INTERVALO);
		assertThat(motivosDe(c, 3)).doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_INTERVALO);
	}

	@Test
	@DisplayName("El borde cuenta: un saldo igual al intervalo también entra con certeza")
	void elBordeDelIntervaloSeSenala() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), new BigDecimal("8500.00"), null);

		assertThat(motivosDe(c, 3)).contains(RevisionAritmeticaPoblacion.MOTIVO_INTERVALO);
	}

	@Test
	void elSaldoSobreLaMaterialidadSeSenala() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), null, new BigDecimal("10000"));

		assertThat(motivosDe(c, 4)).contains(RevisionAritmeticaPoblacion.MOTIVO_MATERIALIDAD);
		assertThat(motivosDe(c, 2)).doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_MATERIALIDAD);
	}

	/**
	 * La regla central de este archivo: sin cuestionario no hay intervalo ni materialidad, y esas dos reglas
	 * <b>no se aplican</b>. No se recurre a un umbral de reemplazo.
	 */
	@Test
	@DisplayName("Sin intervalo ni materialidad, las reglas con umbral no se aplican")
	void sinUmbralesDelModeloEsasReglasNoSeAplican() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), null, null);

		assertThat(c).extracting(CandidatoRevisionDto::motivos)
				.allSatisfy(m -> assertThat(m)
						.doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_INTERVALO)
						.doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_MATERIALIDAD));
		// Las otras cuatro sí siguen funcionando: no dependen de nada del cuestionario.
		assertThat(motivosDe(c, 5)).contains(RevisionAritmeticaPoblacion.MOTIVO_NEGATIVO);
		assertThat(motivosDe(c, 6)).contains(RevisionAritmeticaPoblacion.MOTIVO_CERO);
	}

	/** Un intervalo en cero o negativo tampoco sirve de umbral: se ignora en vez de marcarlo todo. */
	@Test
	void unIntervaloEnCeroNoMarcaTodaLaPoblacion() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), BigDecimal.ZERO, null);

		assertThat(c).extracting(CandidatoRevisionDto::motivos)
				.allSatisfy(m -> assertThat(m).doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_INTERVALO));
	}

	@Test
	void losNegativosYLosCerosSeSenalan() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), null, null);

		assertThat(motivosDe(c, 5)).containsExactly(RevisionAritmeticaPoblacion.MOTIVO_NEGATIVO);
		assertThat(motivosDe(c, 6)).containsExactly(RevisionAritmeticaPoblacion.MOTIVO_CERO);
	}

	/** Un negativo no se compara contra el intervalo: el MUM muestrea unidades monetarias deudoras. */
	@Test
	void unNegativoNoSeComparaContraLosUmbrales() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), new BigDecimal("1"), new BigDecimal("1"));

		assertThat(motivosDe(c, 5)).containsExactly(RevisionAritmeticaPoblacion.MOTIVO_NEGATIVO);
	}

	@Test
	void elCodigoRepetidoSeSenalaEnLasDosFilas() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), null, null);

		assertThat(motivosDe(c, 2)).contains(RevisionAritmeticaPoblacion.MOTIVO_DUPLICADO);
		assertThat(motivosDe(c, 7)).contains(RevisionAritmeticaPoblacion.MOTIVO_DUPLICADO);
		assertThat(motivosDe(c, 1)).doesNotContain(RevisionAritmeticaPoblacion.MOTIVO_DUPLICADO);
	}

	/** Sin código no hay duplicado que detectar, y las filas sin código no se señalan entre sí. */
	@Test
	void lasFilasSinCodigoNoCuentanComoDuplicadas() {
		var sinCodigo = List.of(
				elemento(1, null, "Uno", "100.50"),
				elemento(2, "  ", "Dos", "200.50"),
				elemento(3, null, "Tres", "300.50"));

		assertThat(RevisionAritmeticaPoblacion.revisar(sinCodigo, null, null)).isEmpty();
	}

	/**
	 * El importe redondo <b>ya no es un motivo por elemento</b> (2026-09-24), y este test fija por qué.
	 *
	 * <p>Se probó como motivo contra la planilla real de la cátedra y marcaba <b>93 de 462</b> filas: el 20 %
	 * de los saldos de esa cartera no tiene centavos, así que ser redondo no distinguía nada y ahogaba a los
	 * 11 candidatos que de verdad había. Ahora es un recuento agregado.
	 */
	@Test
	@DisplayName("El importe redondo no ensucia la lista: es un recuento, no un motivo")
	void elImporteRedondoNoEsMotivoPorElemento() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), null, null);

		// La fila 3 (8500.00) es redonda y no tiene ningún otro motivo: no debe aparecer.
		assertThat(motivosDe(c, 3)).isEmpty();
		assertThat(c).extracting(CandidatoRevisionDto::motivos)
				.allSatisfy(m -> assertThat(m).noneMatch(x -> x.toLowerCase().contains("centavos")));
	}

	@Test
	void elRecuentoDeImportesRedondosCuentaSoloLosDeudores() {
		// 8500.00 es el único deudor sin centavos; el 0.00 y el negativo no cuentan.
		assertThat(RevisionAritmeticaPoblacion.contarImportesSinCentavos(cartera())).isEqualTo(1);

		var todoRedondo = List.of(
				elemento(1, "A", "Uno", "100"),
				elemento(2, "B", "Dos", "200"),
				elemento(3, "C", "Tres", "300"));
		assertThat(RevisionAritmeticaPoblacion.contarImportesSinCentavos(todoRedondo)).isEqualTo(3);
		// Y aun así ninguno es candidato: la regla salió de la lista.
		assertThat(RevisionAritmeticaPoblacion.revisar(todoRedondo, null, null)).isEmpty();
	}

	@Test
	@DisplayName("Los candidatos salen de mayor a menor saldo: lo que más dinero pone en juego, primero")
	void seOrdenanPorSaldoDescendente() {
		var c = RevisionAritmeticaPoblacion.revisar(cartera(), new BigDecimal("50000"), null);

		assertThat(c).extracting(CandidatoRevisionDto::saldo).isSortedAccordingTo((a, b) -> b.compareTo(a));
		assertThat(c.get(0).numeroFila()).isEqualTo(4);
	}

	/** Un elemento puede aparecer por más de un motivo, y se listan todos. */
	@Test
	void unElementoPuedeTenerVariosMotivos() {
		var varios = List.of(
				elemento(1, "X", "Grande y repetido", "90000"),
				elemento(2, "X", "El otro X", "12.34"));
		var c = RevisionAritmeticaPoblacion.revisar(varios, new BigDecimal("50000"), new BigDecimal("80000"));

		assertThat(motivosDe(c, 1)).containsExactlyInAnyOrder(
				RevisionAritmeticaPoblacion.MOTIVO_INTERVALO,
				RevisionAritmeticaPoblacion.MOTIVO_MATERIALIDAD,
				RevisionAritmeticaPoblacion.MOTIVO_DUPLICADO);
	}

	/** Una población limpia no produce ruido: si todo está bien, no se señala nada. */
	@Test
	void unaPoblacionLimpiaNoSenalaNada() {
		var limpia = List.of(
				elemento(1, "A", "Uno", "120.97"),
				elemento(2, "B", "Dos", "2181.61"),
				elemento(3, "C", "Tres", "45.13"));

		assertThat(RevisionAritmeticaPoblacion.revisar(limpia, new BigDecimal("50000"), new BigDecimal("50000")))
				.isEmpty();
	}
}
