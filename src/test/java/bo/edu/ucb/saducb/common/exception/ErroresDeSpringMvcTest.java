package bo.edu.ucb.saducb.common.exception;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Excepciones estándar de Spring MVC que, sin un handler propio, caían en el catch-all de GlobalExceptionHandler y
 * respondían 500: esa clase no extiende ResponseEntityExceptionHandler, así que Spring no les da su status por defecto.
 * Mismo problema que el de las tres corregidas el 2026-09-08 en POST /diccionario.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ErroresDeSpringMvcTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	// Encontrado el 2026-09-11 con DELETE /usuarios/: desde Spring 6 la barra final ya no equivale a /usuarios, así que
	// la ruta no coincide con ningún endpoint y Spring la busca como recurso estático (NoResourceFoundException).
	@Test
	void rutaInexistenteDevuelve404() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(delete("/api/v1/usuarios/").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Ruta inexistente"))
				// La ruta pedida no se repite en la respuesta (criterio del 2026-09-16, ver GlobalExceptionHandler).
				.andExpect(jsonPath("$.detail").value("La ruta solicitada no existe."));

		mockMvc.perform(get("/api/v1/no-existe").header("Authorization", "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Ruta inexistente"));
	}

	// La ruta existe pero no admite ese método: 405, con el encabezado Allow que exige la especificación de HTTP.
	@Test
	void metodoNoAdmitidoDevuelve405ConLosMetodosPermitidos() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(delete("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.status").value(405))
				.andExpect(header().string("Allow", allOf(containsString("GET"), containsString("POST"))));
	}

	// Un cuerpo que no es JSON válido es un error del cliente, no del servidor.
	@Test
	void jsonMalFormadoDevuelve400() throws Exception {
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\": "))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}

	// Los tres siguientes fijan que los errores estándar de Spring MVC no devuelvan su mensaje crudo: en inglés,
	// nombrando tipos de Java o repitiendo el valor recibido. Antes del 2026-09-16 lo hacían los tres.

	@Test
	void parametroFaltanteNoExponeElMensajeDeSpring() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(multipart("/api/v1/diccionario").header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Falta el parámetro 'categoria'."))
				.andExpect(jsonPath("$.detail").value(not(containsString("Required"))))
				.andExpect(jsonPath("$.detail").value(not(containsString("String"))));
	}

	@Test
	void tipoDeContenidoNoSoportadoNoExponeElMensajeDeSpring() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(post("/api/v1/diccionario")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(not(containsString("Content-Type"))))
				.andExpect(jsonPath("$.detail").value(not(containsString("not supported"))));
	}

	@Test
	void valorInvalidoNoSeRepiteEnLaRespuesta() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VALOR_QUE_NO_EXISTE")
						.param("nombre", "x")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("El parámetro 'categoria' tiene un valor inválido."))
				.andExpect(jsonPath("$.detail").value(not(containsString("VALOR_QUE_NO_EXISTE"))));
	}

	private String crearAdministradorYObtenerToken() throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Administrador errores MVC");
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.ADMINISTRADOR);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/**
	 * El idioma de los mensajes de validación es una propiedad del sistema, no de quien llama.
	 *
	 * <p>Hibernate Validator traduce según el idioma del pedido, y Spring lo toma del header
	 * {@code Accept-Language}. Hasta el 2026-09-21 eso significaba que un navegador en inglés recibía
	 * "size must be between 0 and 200" dentro de una interfaz que está entera en español. No se
	 * notaba en desarrollo porque el respaldo es el idioma de la JVM, y acá es español; en Cloud Run,
	 * que arranca en inglés, habría salido en inglés siempre.
	 *
	 * <p>El test manda el header a propósito: sin él, pasaría igual estando el defecto presente.
	 */
	@Test
	void losMensajesDeValidacionSonSiempreEnEspanol() throws Exception {
		String token = crearAdministradorYObtenerToken();

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + token)
						.header("Accept-Language", "en-US")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"%s","email":"a@ucb.edu.bo","password":"clave12345","rolSistema":"USUARIO"}"""
								.formatted("a".repeat(151))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("tamaño")))
				.andExpect(jsonPath("$.detail").value(not(containsString("must be"))));
	}

	/**
	 * Fuera del perfil dev, la documentación de la API no existe: ni Swagger UI ni el OpenAPI crudo.
	 *
	 * <p>Los tests corren <b>sin</b> el perfil dev, así que ven la misma configuración que un despliegue
	 * real — que es justo lo que se quiere comprobar. Se piden sin token a propósito: las dos rutas son
	 * públicas en {@code SecurityConfig}, y lo que se prueba es que apagarlas no depende de eso.
	 */
	@Test
	void laDocumentacionDeLaApiNoSeExponeFueraDeDev() throws Exception {
		mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
		mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
	}
}
