package bo.edu.ucb.saducb.modules.muestreo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.muestreo.dto.ColumnaFiltrable;
import bo.edu.ucb.saducb.modules.muestreo.dto.CondicionFiltro;
import bo.edu.ucb.saducb.modules.muestreo.dto.ModoFiltroPoblacion;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Qué columnas se ordenan y filtran, y cómo se leen los filtros (2026-10-02, B6). Sin Spring ni base de datos. */
class FiltrosDePoblacionTest {

	private static final List<String> COLUMNAS = List.of("Código", "Artículo", "Valor total");
	private static final List<Boolean> NUMERICAS = List.of(false, false, true);

	@Test
	void resuelveLasColumnasDelExcelYLasDeSiempre() {
		ColumnaFiltrable valor = FiltrosDePoblacion.columna("c2", COLUMNAS, NUMERICAS, "ordenarPor");
		assertThat(valor.indiceDatos()).isEqualTo(2);
		assertThat(valor.titulo()).isEqualTo("Valor total");
		assertThat(valor.numerica()).isTrue();
		assertThat(FiltrosDePoblacion.columna("c0", COLUMNAS, NUMERICAS, "ordenarPor").numerica()).isFalse();
		assertThat(FiltrosDePoblacion.columna("saldo", null, null, "ordenarPor").sqlFijo()).isEqualTo("p.saldo");
		assertThat(FiltrosDePoblacion.columna(" posicion ", null, null, "ordenarPor").numerica()).isTrue();
		// Sin el dato de V45, una columna del Excel es de texto: nunca falla.
		assertThat(FiltrosDePoblacion.columna("c2", COLUMNAS, null, "ordenarPor").numerica()).isFalse();
	}

	@Test
	void unaColumnaQueNoExisteSeRechazaNombrandoElParametro() {
		assertThatThrownBy(() -> FiltrosDePoblacion.columna("c3", COLUMNAS, NUMERICAS, "ordenarPor"))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessageStartingWith("ordenarPor:");
		assertThatThrownBy(() -> FiltrosDePoblacion.columna("c0", null, null, "filtro"))
				.isInstanceOf(CampoInvalidoException.class);
		assertThatThrownBy(() -> FiltrosDePoblacion.columna("p.saldo; DROP TABLE x", COLUMNAS, NUMERICAS, "filtro"))
				.isInstanceOf(CampoInvalidoException.class);
	}

	@Test
	void leeLosFiltrosConElValorComoTextoOComoNumero() {
		List<CondicionFiltro> c = FiltrosDePoblacion.leer(
				List.of("c1:contiene: Tornillo:M8 ", "c2:MAYOR_O_IGUAL:1000.5", "c2:IGUAL:30", "c0:IGUAL:INV-1"),
				COLUMNAS,
				NUMERICAS);
		// El valor puede tener dos puntos, y el modo va sin distinguir mayúsculas.
		assertThat(c.get(0).modo()).isEqualTo(ModoFiltroPoblacion.CONTIENE);
		assertThat(c.get(0).texto()).isEqualTo("tornillo:m8");
		assertThat(c.get(1).numero()).isEqualByComparingTo(new BigDecimal("1000.5"));
		// «Igual» compara números en una columna numérica y texto en una de texto.
		assertThat(c.get(2).numero()).isEqualByComparingTo("30");
		assertThat(c.get(2).texto()).isNull();
		assertThat(c.get(3).texto()).isEqualTo("inv-1");
		assertThat(FiltrosDePoblacion.leer(null, COLUMNAS, NUMERICAS)).isEmpty();
	}

	@Test
	void rechazaLoQueNoTieneSentido() {
		for (String f : List.of("c1:MAYOR:5", "c2:MAYOR:abc", "c1:PARECIDO:x", "sin-formato", "c1:CONTIENE:  ")) {
			assertThatThrownBy(() -> FiltrosDePoblacion.leer(List.of(f), COLUMNAS, NUMERICAS))
					.as(f)
					.isInstanceOf(CampoInvalidoException.class)
					.hasMessageStartingWith("filtro:");
		}
		assertThatThrownBy(() -> FiltrosDePoblacion.leer(List.of("c1:CONTIENE:" + "x".repeat(101)), COLUMNAS, NUMERICAS))
				.isInstanceOf(CampoInvalidoException.class);
		List<String> muchos = Collections.nCopies(FiltrosDePoblacion.MAX_FILTROS + 1, "c1:CONTIENE:a");
		assertThatThrownBy(() -> FiltrosDePoblacion.leer(muchos, COLUMNAS, NUMERICAS))
				.isInstanceOf(CampoInvalidoException.class);
	}

	@Test
	void unaColumnaEsNumericaSiTieneAlgunNumeroYNingunOtroValor() {
		List<List<Object>> filas = new ArrayList<>();
		filas.add(Arrays.asList(1, "A", null, true, null));
		filas.add(Arrays.asList(2.5, 3, null, 4, null));
		filas.add(null);
		assertThat(FiltrosDePoblacion.columnasNumericas(List.of("a", "b", "c", "d", "e", "f"), filas))
				// número; texto y número; vacía; booleano; vacía; más allá de las filas
				.containsExactly(true, false, false, false, false, false);
		assertThat(FiltrosDePoblacion.columnasNumericas(null, filas)).isNull();
	}
}
