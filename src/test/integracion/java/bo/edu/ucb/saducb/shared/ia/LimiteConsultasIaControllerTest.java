package bo.edu.ucb.saducb.shared.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * El límite de consultas a la IA por proyecto, contra el servicio de IA falso y con un tope de 2: se gasta entre todas
 * las sub-fases, la que pasa el tope ni llega a la IA, una que falla no gasta y cada proyecto tiene el suyo.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class LimiteConsultasIaControllerTest {

	private static final String PASSWORD = "clave12345";
	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();
	private static final String RUTA_RIESGOS = "/ia/sugerir-riesgos";
	private static final String RUTA_ASUNTOS = "/ia/sugerir-asuntos-clave";
	private static final String VACIA = """
			{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""";

	@DynamicPropertySource
	static void configurar(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.ia.url", IA::url);
		registro.add("sad-ucb.ia.timeout-respuesta", () -> "5s");
		registro.add("sad-ucb.ia.consultas-por-proyecto", () -> "2");
	}

	@AfterAll
	static void detener() {
		IA.detener();
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private record Escenario(String token, Map<String, Long> fases) {

		Long fase(String codigo) {
			return fases.get(codigo);
		}
	}

	@BeforeEach
	void preparar() {
		IA.reiniciar();
		IA.responder(RUTA_RIESGOS, 200, VACIA);
		IA.responder(RUTA_ASUNTOS, 200, VACIA);
	}

	@Test
	void elTopeEsDelProyectoYLaConsultaDeMasNoLlegaALaIa() throws Exception {
		Escenario e = armar();
		uso(e).andExpect(jsonPath("$.usadas").value(0))
				.andExpect(jsonPath("$.limite").value(2))
				.andExpect(jsonPath("$.restantes").value(2));

		sugerirRiesgos(e).andExpect(status().isOk());
		sugerirAsuntos(e).andExpect(status().isOk());
		uso(e).andExpect(jsonPath("$.usadas").value(2)).andExpect(jsonPath("$.restantes").value(0));

		// Otra sub-fase, el mismo proyecto: ya no quedan.
		sugerirRiesgos(e)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Límite de consultas de IA"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("sus 2 consultas")));
		assertThat(IA.peticiones(RUTA_RIESGOS)).hasSize(1);

		// El rechazo libera la sub-fase: el siguiente intento recibe el mismo aviso, no «Consulta en curso».
		sugerirRiesgos(e).andExpect(jsonPath("$.title").value("Límite de consultas de IA"));
	}

	@Test
	void unaConsultaQueFallaNoGastaDelTope() throws Exception {
		Escenario e = armar();
		IA.responder(RUTA_RIESGOS, 500, "{}");
		sugerirRiesgos(e).andExpect(status().isServiceUnavailable());
		uso(e).andExpect(jsonPath("$.usadas").value(0));

		IA.responder(RUTA_RIESGOS, 200, VACIA);
		sugerirRiesgos(e).andExpect(status().isOk());
		uso(e).andExpect(jsonPath("$.usadas").value(1)).andExpect(jsonPath("$.restantes").value(1));
	}

	@Test
	void cadaProyectoTieneSuPropioTope() throws Exception {
		Escenario agotado = armar();
		sugerirRiesgos(agotado).andExpect(status().isOk());
		sugerirRiesgos(agotado).andExpect(status().isOk());

		Escenario otro = armar();
		sugerirRiesgos(otro).andExpect(status().isOk());
		uso(otro).andExpect(jsonPath("$.usadas").value(1));
	}

	@Test
	void soloLosMiembrosVenElUso() throws Exception {
		Escenario e = armar();
		Escenario ajeno = armar();
		mockMvc.perform(get("/api/v1/fases/" + e.fase("4.3") + "/consultas-ia")
						.header("Authorization", "Bearer " + ajeno.token()))
				.andExpect(status().isForbidden());
	}

	private ResultActions uso(Escenario e) throws Exception {
		return mockMvc.perform(get("/api/v1/fases/" + e.fase("5.1") + "/consultas-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());
	}

	private ResultActions sugerirRiesgos(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos/sugerencias-ia")
				.header("Authorization", "Bearer " + e.token()));
	}

	private ResultActions sugerirAsuntos(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave/sugerencias-ia")
				.header("Authorization", "Bearer " + e.token()));
	}

	private Escenario armar() throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Limite IA");
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

		String sesion = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(sesion, "$.accessToken");

		String proyecto = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Auditoria %s","razonSocial":"Entidad de prueba S.A.","fechaInicio":"2026-01-01",\
								"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1",\
								"rolCreador":"SENIOR","miembros":[]}""".formatted(UUID.randomUUID())))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(proyecto, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));

		// La 5.1 pide algo que leer: con la actividad de la entidad alcanza.
		mockMvc.perform(put("/api/v1/fases/" + fases.get("1.2") + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"actividadPrincipal\":\"Comercializadora de repuestos\"}"))
				.andExpect(status().isOk());
		return new Escenario(token, fases);
	}
}
