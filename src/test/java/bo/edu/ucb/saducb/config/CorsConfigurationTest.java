package bo.edu.ucb.saducb.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

	// El frontend lee el nombre del archivo de las descargas de Content-Disposition: tiene que estar expuesto, o el
	// navegador se lo esconde y todo baja con el nombre genérico (2026-10-15).
	@Test
	void unaRespuestaAlFrontendExponeContentDisposition() throws Exception {
		mockMvc.perform(get("/actuator/health").header(HttpHeaders.ORIGIN, "http://localhost:5173"))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
						org.hamcrest.Matchers.containsString(HttpHeaders.CONTENT_DISPOSITION)));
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
