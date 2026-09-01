package bo.edu.ucb.saducb.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CorsConfigurationTest {

	@Autowired
	private MockMvc mockMvc;

	// Un preflight desde un origen permitido (default de dev, ej. Vite) recibe el header que
	// habilita al navegador a dejar pasar la llamada real del frontend.
	@Test
	void preflightDesdeOrigenPermitidoDevuelveAccessControlAllowOrigin() throws Exception {
		mockMvc.perform(options("/api/v1/proyectos")
						.header(HttpHeaders.ORIGIN, "http://localhost:5173")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
	}

	// Un origen fuera de la whitelist no recibe el header — el navegador bloquearía la llamada real.
	@Test
	void preflightDesdeOrigenNoPermitidoNoDevuelveAccessControlAllowOrigin() throws Exception {
		mockMvc.perform(options("/api/v1/proyectos")
						.header(HttpHeaders.ORIGIN, "https://sitio-no-autorizado.com")
						.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
				.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}
}
