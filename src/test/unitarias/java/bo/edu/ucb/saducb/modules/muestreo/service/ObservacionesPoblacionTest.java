package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Las observaciones sobre la población (V39), sin base de datos. */
class ObservacionesPoblacionTest {

	private static PoblacionElemento registro(int posicion, String codigo, String saldo) {
		return new PoblacionElemento(1L, posicion, (long) posicion, codigo, "Cliente " + posicion, saldo == null ? null : new BigDecimal(saldo));
	}

	private static final List<PoblacionElemento> POBLACION = List.of(
			registro(1, "A", "150.00"),
			registro(2, "B", null),
			registro(3, "C", "-20.00"),
			registro(4, "C", "0"),
			registro(5, "D", "80.50"));

	private static int cantidad(List<ObservacionesPoblacion.Grupo> grupos, String clave) {
		return grupos.stream().filter(g -> g.clave().equals(clave)).findFirst().orElseThrow().registros().size();
	}

	@Test
	void cadaReglaEncuentraLoSuyo() {
		List<ObservacionesPoblacion.Grupo> grupos = ObservacionesPoblacion.revisar(POBLACION, new BigDecimal("100"));
		assertThat(cantidad(grupos, "SOBRE_MATERIALIDAD")).isEqualTo(1);
		assertThat(cantidad(grupos, "SIN_SALDO")).isEqualTo(1);
		assertThat(cantidad(grupos, "NEGATIVO")).isEqualTo(1);
		assertThat(cantidad(grupos, "CERO")).isEqualTo(1);
		assertThat(cantidad(grupos, "CODIGO_REPETIDO")).isEqualTo(2);
	}

	/** Sin materialidad en 4.1, la única regla con umbral no se aplica: no se inventa uno de reemplazo. */
	@Test
	void sinMaterialidadNoSeAplicaEsaRegla() {
		assertThat(ObservacionesPoblacion.revisar(POBLACION, null))
				.noneMatch(g -> g.clave().equals("SOBRE_MATERIALIDAD"));
	}

	@Test
	void losRedondosSeCuentanAparte() {
		assertThat(ObservacionesPoblacion.contarImportesSinCentavos(POBLACION)).isEqualTo(1); // 150.00
	}

	@Test
	void elTextoTraeElEncabezadoYElDetalle() {
		String texto = ObservacionesPoblacion.comoTexto(
				"Cuentas por cobrar", "cartera.xlsx", POBLACION, new BigDecimal("210.50"), new BigDecimal("100"), "Bs",
				OffsetDateTime.of(2026, 9, 30, 10, 0, 0, 0, ZoneOffset.UTC));
		assertThat(texto)
				.contains("Muestreo:  Cuentas por cobrar")
				.contains("cartera.xlsx — 5 registros, saldo total Bs 210,50")
				.contains("Materialidad de ejecución (4.1): Bs 100,00")
				.contains("1. Saldo igual o mayor que la materialidad de ejecución (1)")
				.contains("Registros sin saldo (1)")
				.contains("(sin saldo)")
				.contains("Bs -20,00");
	}

	// Un N° de factura repetido es una alerta clásica (2026-10-08). Solo con una columna de número: sin ella, el número
	// es el de la fila del Excel y nunca se repite.
	@Test
	void unNumeroRepetidoSeObservaSoloConColumnaDeNumero() {
		List<PoblacionElemento> poblacion = List.of(
				new PoblacionElemento(1L, 1, 101L, "A", "Uno", new BigDecimal("10")),
				new PoblacionElemento(1L, 2, 102L, "B", "Dos", new BigDecimal("20")),
				new PoblacionElemento(1L, 3, 101L, "C", "Tres", new BigDecimal("30")));
		List<ObservacionesPoblacion.Grupo> conNumero =
				ObservacionesPoblacion.revisar(poblacion, null, new ObservacionesPoblacion.Columnas("Cliente", "Saldo", true, "Factura"));
		assertThat(cantidad(conNumero, "NUMERO_REPETIDO")).isEqualTo(2);
		assertThat(conNumero.stream().filter(g -> g.clave().equals("NUMERO_REPETIDO")).findFirst().orElseThrow().titulo())
				.isEqualTo("«Factura» que se repite");
		assertThat(ObservacionesPoblacion.revisar(poblacion, null, new ObservacionesPoblacion.Columnas("Cliente", "Saldo", true)))
				.noneMatch(g -> g.clave().equals("NUMERO_REPETIDO"));
	}
}
