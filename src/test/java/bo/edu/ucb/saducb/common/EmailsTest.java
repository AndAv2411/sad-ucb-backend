package bo.edu.ucb.saducb.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class EmailsTest {

	@Test
	void quitaLosEspaciosYPasaAMinusculas() {
		assertThat(Emails.normalizar("  Ana.Perez@UCB.edu.bo\t")).isEqualTo("ana.perez@ucb.edu.bo");
	}

	@Test
	void nullSigueSiendoNull() {
		assertThat(Emails.normalizar(null)).isNull();
	}

	// Con Locale.ROOT el resultado no depende del idioma del servidor: en turco, «I».toLowerCase() es «ı» sin punto.
	@Test
	void noDependeDelLocaleDelServidor() {
		Locale anterior = Locale.getDefault();
		try {
			Locale.setDefault(Locale.forLanguageTag("tr-TR"));
			assertThat(Emails.normalizar("INFO@UCB.EDU.BO")).isEqualTo("info@ucb.edu.bo");
		} finally {
			Locale.setDefault(anterior);
		}
	}
}
