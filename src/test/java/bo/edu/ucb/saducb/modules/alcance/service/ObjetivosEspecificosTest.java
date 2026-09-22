package bo.edu.ucb.saducb.modules.alcance.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Partir los objetivos específicos en lista. Sin Spring: es una función pura.
 *
 * <p>Los mismos casos están en {@code src/lib/__tests__/objetivos.spec.ts} del frontend, que tiene su propia copia de
 * la regla: si una cambia sin la otra, el formulario y el borrador del MPA dejan de mostrar la misma lista.
 */
class ObjetivosEspecificosTest {

	@Test
	void unObjetivoPorLinea() {
		assertThat(ObjetivosEspecificos.partir("Verificar CxC\nValuar inventarios"))
				.containsExactly("Verificar CxC", "Valuar inventarios");
	}

	// Los datos escritos a mano antes de la lista vienen numerados: la numeración la pone el sistema.
	@Test
	void quitaLaNumeracionYLasVinetasEscritasAMano() {
		assertThat(ObjetivosEspecificos.partir("1. Verificar CxC\n2) Valuar inventarios\n3- Revisar nómina"))
				.containsExactly("Verificar CxC", "Valuar inventarios", "Revisar nómina");
		assertThat(ObjetivosEspecificos.partir("- Uno\n• Dos\n* Tres\n– Cuatro"))
				.containsExactly("Uno", "Dos", "Tres", "Cuatro");
	}

	// Sin espacio después no es numeración: es parte del texto.
	@Test
	void noConfundeUnNumeroDelTextoConLaNumeracion() {
		assertThat(ObjetivosEspecificos.partir("1.5 % de materialidad sobre ventas"))
				.containsExactly("1.5 % de materialidad sobre ventas");
		assertThat(ObjetivosEspecificos.partir("2026 como año de cierre")).containsExactly("2026 como año de cierre");
	}

	// Una sola línea con comas es un objetivo, no varios: partirla sería adivinar.
	@Test
	void unaLineaConComasEsUnSoloObjetivo() {
		assertThat(ObjetivosEspecificos.partir("CxC, inventarios")).containsExactly("CxC, inventarios");
	}

	@Test
	void ignoraLineasVaciasYSaltosDeWindows() {
		assertThat(ObjetivosEspecificos.partir("  Uno  \r\n\r\n   \nDos\n")).containsExactly("Uno", "Dos");
	}

	@Test
	void sinTextoNoHayObjetivos() {
		assertThat(ObjetivosEspecificos.partir(null)).isEmpty();
		assertThat(ObjetivosEspecificos.partir("   \n  ")).isEmpty();
	}
}
