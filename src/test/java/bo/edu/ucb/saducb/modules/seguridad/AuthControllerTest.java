package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	private String emailUnico() {
		return "test-" + UUID.randomUUID() + "@ucb.edu.bo";
	}

	private String registrarJson(String nombre, String email, String password) {
		return """
				{"nombre":"%s","email":"%s","password":"%s"}""".formatted(nombre, email, password);
	}

	private String loginJson(String email, String password) {
		return """
				{"email":"%s","password":"%s"}""".formatted(email, password);
	}

	private String registrarYLoguear(String email) throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", email, PASSWORD)))
				.andExpect(status().isCreated());

		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	// Registro exitoso devuelve el usuario creado; login inmediato con esas credenciales devuelve access + refresh token.
	@Test
	void registroYLoginExitoso() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Ana Pérez", email, PASSWORD)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.rolSistema").value("USUARIO"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty());
	}

	// Password incorrecta en el login rechaza con 401, sin filtrar si el email existe o no.
	@Test
	void loginConPasswordIncorrectaDevuelve401() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registrarJson("Ana Pérez", email, PASSWORD)));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, "clave-incorrecta")))
				.andExpect(status().isUnauthorized());
	}

	// /auth/me sin header Authorization rechaza con 401 (ruta protegida por el filtro JWT, no por @PreAuthorize).
	@Test
	void meSinTokenDevuelve401() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
	}

	// Con un access token válido, /auth/me devuelve el perfil del usuario autenticado.
	@Test
	void meConTokenValidoDevuelvePerfil() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	// Logout revoca el access token (queda en token_revocado); usarlo después de logout debe rechazar con 401.
	@Test
	void logoutRevocaElAccessToken() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isUnauthorized());
	}

	// Cada /refresh emite un refresh token nuevo distinto del anterior (rotación); reusar el viejo ya consumido rechaza con 401.
	@Test
	void refreshRotaElTokenYRechazaReuso() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registrarJson("Ana Pérez", email, PASSWORD)));
		String loginBody = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String refreshToken = JsonPath.read(loginBody, "$.refreshToken");

		String refreshJson = """
				{"refreshToken":"%s"}""".formatted(refreshToken);

		String refreshedBody = mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(refreshJson))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String nuevoRefreshToken = JsonPath.read(refreshedBody, "$.refreshToken");
		assertThat(nuevoRefreshToken).isNotEqualTo(refreshToken);

		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(refreshJson))
				.andExpect(status().isUnauthorized());
	}
}
