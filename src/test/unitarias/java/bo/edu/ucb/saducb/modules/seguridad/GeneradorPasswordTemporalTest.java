package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.seguridad.service.GeneradorPasswordTemporal;
import bo.edu.ucb.saducb.modules.seguridad.validation.PasswordSeguraValidator;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Unitario puro: el generador no depende de Spring ni de la base, así que no hace falta levantar
 * nada.
 */
class GeneradorPasswordTemporalTest {

	private static final int REPETICIONES = 1000;

	private final GeneradorPasswordTemporal generador = new GeneradorPasswordTemporal();

	/**
	 * El test que sostiene la afirmación de "cumple la política por construcción": se valida contra el
	 * MISMO validador que aplica la API, no contra una copia de la regla escrita acá. Si alguien
	 * cambia @PasswordSegura (sube el mínimo, exige un símbolo) y se olvida del generador, este test
	 * lo atrapa; una aserción escrita a mano sobre el largo no lo haría.
	 */
	@Test
	void laContrasenaGeneradaSiempreCumpleLaPoliticaDeLaApi() {
		PasswordSeguraValidator validador = new PasswordSeguraValidator();
		for (int i = 0; i < REPETICIONES; i++) {
			String password = generador.generar();
			assertThat(validador.isValid(password, null))
					.withFailMessage("No cumple @PasswordSegura: %s", password)
					.isTrue();
		}
	}

	/**
	 * Es el punto de toda la clase: esta contraseña se dicta por teléfono. Una ele minúscula junto a
	 * un uno, o una o junto a un cero, convierte el restablecimiento en una discusión.
	 */
	@Test
	void noUsaCaracteresQueSeConfundenAlDictarla() {
		for (int i = 0; i < REPETICIONES; i++) {
			assertThat(generador.generar()).doesNotContainAnyWhitespaces().doesNotContain("l", "o", "i", "0", "1");
		}
	}

	/** Forma esperada: tres grupos de cuatro, para leerla de a pedazos. */
	@Test
	void vieneEnTresGruposDeCuatroSeparadosPorGuiones() {
		assertThat(generador.generar()).matches("[a-z2-9]{4}-[a-z2-9]{4}-[a-z2-9]{4}");
	}

	/**
	 * No es una prueba de aleatoriedad —no se puede hacer con un test—, es una red contra el error
	 * tonto de devolver una constante o de instanciar el SecureRandom con una semilla fija.
	 */
	@Test
	void generaUnaContrasenaDistintaCadaVez() {
		Set<String> generadas = new HashSet<>();
		for (int i = 0; i < REPETICIONES; i++) {
			generadas.add(generador.generar());
		}
		assertThat(generadas).hasSize(REPETICIONES);
	}

	/**
	 * La letra y el dígito obligatorios se colocan primero y después se baraja. Sin el barajado
	 * caerían siempre en las dos primeras posiciones, y el patrón sería predecible. Se comprueba mirando
	 * que en algún momento la primera posición sea un dígito: con el barajado pasa ~1 de cada 4 veces,
	 * sin él no pasa nunca.
	 */
	@Test
	void noDejaLaLetraYElDigitoObligatoriosSiempreAlPrincipio() {
		boolean algunaEmpiezaConDigito = false;
		for (int i = 0; i < REPETICIONES && !algunaEmpiezaConDigito; i++) {
			algunaEmpiezaConDigito = Character.isDigit(generador.generar().charAt(0));
		}
		assertThat(algunaEmpiezaConDigito).isTrue();
	}
}
