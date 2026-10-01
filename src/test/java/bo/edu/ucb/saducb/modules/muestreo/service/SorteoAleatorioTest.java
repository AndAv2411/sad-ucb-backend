package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/**
 * El sorteo del muestreo aleatorio simple (V39), sin base de datos: reproducible por semilla, sin repetidos salvo que
 * se pidan, y sin sesgo evidente.
 */
class SorteoAleatorioTest {

	private static final List<Integer> REGISTROS = IntStream.rangeClosed(1, 100).boxed().toList();

	private static List<Integer> sortear(int tamano, long semilla, boolean duplicados) {
		return SorteoAleatorio.seleccionar(REGISTROS, Integer::intValue, tamano, semilla, duplicados);
	}

	@Test
	void laMismaSemillaDaSiempreLaMismaSeleccion() {
		assertThat(sortear(10, 42, false)).isEqualTo(sortear(10, 42, false));
		assertThat(sortear(10, 42, false)).isNotEqualTo(sortear(10, 43, false));
	}

	/**
	 * Fija la secuencia para siempre: si alguien cambia el generador o el algoritmo, las muestras ya documentadas en los
	 * papeles de trabajo dejarían de poder reproducirse. Este test lo impide. {@code java.util.Random} tiene el algoritmo
	 * fijado por la especificación de Java, así que no cambia entre máquinas ni versiones.
	 */
	@Test
	void laSecuenciaQuedaFijadaParaSiempre() {
		assertThat(sortear(5, 12345, false)).containsExactly(12, 52, 56, 96, 98);
	}

	@Test
	void sinDuplicadosNoRepiteYVieneOrdenada() {
		List<Integer> seleccion = sortear(100, 7, false);
		assertThat(seleccion).isEqualTo(REGISTROS);
		assertThat(sortear(30, 7, false)).doesNotHaveDuplicates().isSorted();
	}

	@Test
	void sinDuplicadosNoSePidenMasDeLosQueHay() {
		assertThatThrownBy(() -> sortear(101, 1, false)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void conDuplicadosPuedeSacarMasDeLosQueHay() {
		List<Integer> seleccion = SorteoAleatorio.seleccionar(List.of(1, 2), Integer::intValue, 10, 3, true);
		assertThat(seleccion).hasSize(10).containsOnly(1, 2).isSorted();
	}

	/** Cada registro con la misma probabilidad: en 20 000 sorteos de 1 entre 10, ninguno se aparta mucho del 10 %. */
	@Test
	void cadaRegistroTieneLaMismaProbabilidad() {
		List<Integer> diez = IntStream.rangeClosed(1, 10).boxed().toList();
		Map<Integer, Integer> veces = new HashMap<>();
		for (long semilla = 0; semilla < 20_000; semilla++) {
			int salio = SorteoAleatorio.seleccionar(diez, Integer::intValue, 1, semilla, false).getFirst();
			veces.merge(salio, 1, Integer::sum);
		}
		assertThat(veces.values()).allSatisfy(n -> assertThat(n).isBetween(1_800, 2_200));
	}

	@Test
	void laSemillaGeneradaCabeEnUnEnteroPositivo() {
		for (int i = 0; i < 1000; i++) {
			assertThat(SorteoAleatorio.nuevaSemilla()).isBetween(1L, SorteoAleatorio.SEMILLA_MAXIMA);
		}
	}
}
