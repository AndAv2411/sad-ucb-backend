package bo.edu.ucb.saducb.modules.sistema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasKey;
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
import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import bo.edu.ucb.saducb.shared.ia.ServicioIaFalso;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * «Estado del sistema» (V66, pedido del panelista del 2026-10-16): la salud de cada servicio, los 500 con su referencia,
 * las fallas de la IA con su causa, los errores del navegador, lo que no se registra (los 4xx, la salud de la IA) y la
 * purga. Contra un servicio de IA falso, como los tests de las sugerencias.
 */
@Import({TestcontainersConfiguration.class, SistemaControllerTest.ControladorQueFalla.class})
@SpringBootTest
@AutoConfigureMockMvc
class SistemaControllerTest {

	private static final String PASSWORD = "clave12345";
	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();

	@DynamicPropertySource
	static void apuntarAlServicioFalso(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.ia.url", IA::url);
		registro.add("sad-ucb.ia.timeout-respuesta", () -> "2s");
	}

	/** Un endpoint que falla con algo inesperado, solo en este test. */
	@RestController
	static class ControladorQueFalla {
		@GetMapping("/api/v1/prueba-sistema/romper")
		void romper() {
			throw new IllegalStateException("Falla de prueba del estado del sistema");
		}
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private RegistroSistemaService registroSistemaService;

	@BeforeEach
	void reiniciarIa() {
		IA.reiniciar();
		IA.responder("/health", 200, "{\"status\": \"ok\"}");
	}

	private Usuario crearUsuario(String nombre, RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(Usuario usuario) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private ResultActions como(String token, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder p)
			throws Exception {
		return mockMvc.perform(p.header("Authorization", "Bearer " + token));
	}

	private String registros(String admin, String filtros) throws Exception {
		return como(admin, get("/api/v1/sistema/registros?" + filtros))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	@Test
	void elAdministradorVeLaSaludDeCadaServicio() throws Exception {
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		como(admin, get("/api/v1/sistema/estado"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.backend.estado").value("FUNCIONANDO"))
				.andExpect(jsonPath("$.backend.datos", hasKey("Versión")))
				.andExpect(jsonPath("$.baseDeDatos.estado").value("FUNCIONANDO"))
				.andExpect(jsonPath("$.baseDeDatos.datos['Última migración']").value("V66"))
				.andExpect(jsonPath("$.ia.estado").value("FUNCIONANDO"))
				.andExpect(jsonPath("$.errores24h", hasKey("BACKEND")))
				.andExpect(jsonPath("$.errores24h", hasKey("FRONTEND")))
				.andExpect(jsonPath("$.errores24h", hasKey("IA")));
	}

	@Test
	void soloElAdministrador() throws Exception {
		String usuario = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		como(usuario, get("/api/v1/sistema/estado")).andExpect(status().isForbidden());
		como(usuario, get("/api/v1/sistema/registros")).andExpect(status().isForbidden());
		// Sin sesión, 401, y también con su referencia: el filtro va antes de la seguridad.
		mockMvc.perform(get("/api/v1/sistema/estado"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().exists("X-Referencia"));
	}

	/** Un 500 lleva la referencia en la cabecera y en el cuerpo, y queda registrado con ella. */
	@Test
	void unErrorInternoQuedaConSuReferencia() throws Exception {
		Usuario ana = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		ResultActions respuesta = como(token(ana), get("/api/v1/prueba-sistema/romper"))
				.andExpect(status().isInternalServerError())
				.andExpect(header().exists("X-Referencia"));
		String referencia = respuesta.andReturn().getResponse().getHeader("X-Referencia");
		respuesta.andExpect(jsonPath("$.referencia").value(referencia))
				// El mensaje al usuario sigue sin detalles internos.
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(containsString("IllegalState"))));

		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		String lista = registros(admin, "q=" + referencia);
		assertThat(JsonPath.<Integer>read(lista, "$.page.totalElements")).isEqualTo(1);
		assertThat(JsonPath.<String>read(lista, "$.content[0].origen")).isEqualTo("BACKEND");
		assertThat(JsonPath.<String>read(lista, "$.content[0].ruta")).isEqualTo("GET /api/v1/prueba-sistema/romper");
		assertThat(JsonPath.<String>read(lista, "$.content[0].mensaje")).contains("IllegalStateException");
		assertThat(JsonPath.<String>read(lista, "$.content[0].detalle")).contains("ControladorQueFalla");
		assertThat(JsonPath.<String>read(lista, "$.content[0].usuarioNombre")).isEqualTo("Ana Quispe");
		assertThat(JsonPath.<Integer>read(lista, "$.content[0].estadoHttp")).isEqualTo(500);
	}

	/** Los errores del pedido (una ruta que no existe) no son fallas: no se registran. */
	@Test
	void losErroresDelPedidoNoSeRegistran() throws Exception {
		String ruta = "/api/v1/no-existe-" + UUID.randomUUID();
		String usuario = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		como(usuario, get(ruta)).andExpect(status().isNotFound());
		assertThat(jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM registro_sistema WHERE ruta LIKE ?", Long.class, "%" + ruta + "%")).isZero();
	}

	/**
	 * Una falla de la IA en una operación queda con su causa técnica. Las consultas de estado que fallan (el estado de
	 * la base en el diccionario, la salud) no dejan registro: cada visita al diccionario con la IA caída lo repetiría.
	 */
	@Test
	void unaFallaDeLaIaQuedaConSuCausaYLasConsultasDeEstadoNoRegistran() throws Exception {
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		MockMultipartFile archivo =
				new MockMultipartFile("archivo", "nia240.pdf", "application/pdf", "texto".getBytes(StandardCharsets.UTF_8));
		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Documento " + UUID.randomUUID())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long documento = ((Number) JsonPath.read(subida, "$.id")).longValue();
		IA.responder(500, "{\"detail\": \"se cayó\"}");
		ResultActions respuesta = como(admin, post("/api/v1/diccionario/" + documento + "/ia"))
				.andExpect(status().isServiceUnavailable());
		String referencia = respuesta.andReturn().getResponse().getHeader("X-Referencia");
		respuesta.andExpect(jsonPath("$.referencia").value(referencia));
		String lista = registros(admin, "origen=IA&q=" + referencia);
		assertThat(JsonPath.<Integer>read(lista, "$.page.totalElements")).isEqualTo(1);
		assertThat(JsonPath.<String>read(lista, "$.content[0].ruta")).isEqualTo("POST /api/v1/diccionario/" + documento + "/ia");
		assertThat(JsonPath.<String>read(lista, "$.content[0].detalle")).isNotBlank();

		long antes = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM registro_sistema WHERE origen = 'IA'", Long.class);
		como(admin, get("/api/v1/diccionario/ia/base"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.referencia").doesNotExist());
		IA.responder("/health", 500, "{}");
		como(admin, get("/api/v1/sistema/estado"))
				.andExpect(jsonPath("$.ia.estado").value("SIN_RESPUESTA"))
				.andExpect(jsonPath("$.errores24h.IA").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM registro_sistema WHERE origen = 'IA'", Long.class))
				.isEqualTo(antes);
	}

	/** El navegador reporta: sin query string ni hash en la ruta, con su navegador, y con un tope por usuario. */
	@Test
	void losErroresDelNavegadorSeReportanConTope() throws Exception {
		Usuario ana = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		String tokenAna = token(ana);
		String marca = UUID.randomUUID().toString();
		como(tokenAna, post("/api/v1/sistema/errores-cliente")
						.header(HttpHeaders.USER_AGENT, "Navegador de prueba")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"mensaje\":\"TypeError %s\",\"detalle\":\"at x (app.js:1:2)\",\"ruta\":\"/definir-password?token=secreto#x\"}"
								.formatted(marca)))
				.andExpect(status().isNoContent());
		List<String> rutas = jdbcTemplate.queryForList(
				"SELECT ruta FROM registro_sistema WHERE origen = 'FRONTEND' AND mensaje LIKE ?", String.class, "%" + marca + "%");
		assertThat(rutas).containsExactly("/definir-password");
		assertThat(jdbcTemplate.queryForObject(
				"SELECT navegador FROM registro_sistema WHERE mensaje LIKE ?", String.class, "%" + marca + "%"))
				.isEqualTo("Navegador de prueba");

		// Sin mensaje, 400; sin sesión, 401.
		como(tokenAna, post("/api/v1/sistema/errores-cliente").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/sistema/errores-cliente").contentType(MediaType.APPLICATION_JSON)
						.content("{\"mensaje\":\"x\"}"))
				.andExpect(status().isUnauthorized());

		// Un error en un bucle no llena la tabla: después de 30 en 10 minutos, se descartan (204 igual).
		String tokenBruno = token(crearUsuario("Bruno", RolSistema.USUARIO));
		String otra = UUID.randomUUID().toString();
		for (int i = 0; i < 35; i++) {
			como(tokenBruno, post("/api/v1/sistema/errores-cliente").contentType(MediaType.APPLICATION_JSON)
							.content("{\"mensaje\":\"bucle %s\"}".formatted(otra)))
					.andExpect(status().isNoContent());
		}
		assertThat(jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM registro_sistema WHERE mensaje LIKE ?", Long.class, "%" + otra + "%")).isEqualTo(30L);
	}

	@Test
	void laPurgaBorraLoQuePasoLaRetencion() throws Exception {
		String vieja = "vieja-" + UUID.randomUUID();
		String nueva = "nueva-" + UUID.randomUUID();
		jdbcTemplate.update("INSERT INTO registro_sistema (origen, nivel, mensaje, creado_en) "
				+ "VALUES ('BACKEND', 'ERROR', ?, now() - interval '40 days')", vieja);
		jdbcTemplate.update("INSERT INTO registro_sistema (origen, nivel, mensaje) VALUES ('BACKEND', 'ERROR', ?)", nueva);
		assertThat(registroSistemaService.purgar()).isGreaterThanOrEqualTo(1);
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM registro_sistema WHERE mensaje IN (?, ?)",
				Long.class, vieja, nueva)).isEqualTo(1L);
	}
}
