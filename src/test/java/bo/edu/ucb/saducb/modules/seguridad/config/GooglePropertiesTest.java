package bo.edu.ucb.saducb.modules.seguridad.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class GooglePropertiesTest {

	private static GoogleProperties con(List<String> dominios) {
		return new GoogleProperties("id", dominios, "https://www.googleapis.com/oauth2/v3/certs");
	}

	// Sin dominios configurados entra cualquier cuenta de Google: decisión del 2026-09-30.
	@Test
	void sinDominiosConfiguradosEntraCualquiera() {
		assertThat(con(List.of()).dominioPermitido("ana@gmail.com")).isTrue();
		assertThat(con(List.of(" ", "")).dominioPermitido("ana@hotmail.com")).isTrue();
	}

	@Test
	void conDominiosSoloEntranEsos() {
		GoogleProperties ucb = con(List.of(" UCB.edu.bo ", "otra.edu.bo"));
		assertThat(ucb.dominioPermitido("ana@ucb.edu.bo")).isTrue();
		assertThat(ucb.dominioPermitido("ana@otra.edu.bo")).isTrue();
		assertThat(ucb.dominioPermitido("ana@gmail.com")).isFalse();
		// Un subdominio no es el dominio.
		assertThat(ucb.dominioPermitido("ana@est.ucb.edu.bo")).isFalse();
	}

	@Test
	void sinClientIdNoEstaConfigurado() {
		assertThat(new GoogleProperties(" ", List.of(), "x").configurado()).isFalse();
		assertThat(con(List.of()).configurado()).isTrue();
	}
}
