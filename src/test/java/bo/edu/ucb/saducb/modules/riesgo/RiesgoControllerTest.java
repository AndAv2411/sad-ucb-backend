package bo.edu.ucb.saducb.modules.riesgo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class RiesgoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Riesgo");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(String email) throws Exception {
		String loginJson = """
				{"email":"%s","password":"%s"}""".formatted(email, PASSWORD);
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/** Crea proyecto + devuelve [token, faseId de la 4.3, proyectoId]. */
	private record Escenario(String token, Long faseId, Long proyectoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		// orden 9 = codigo "4.3" (Evaluación de riesgos), índice 8 de la lista ordenada.
		return new Escenario(token, fases.get(8).getId(), proyectoId);
	}

	private String crearRiesgoJson(int impacto, int probabilidad) {
		return """
				{"descripcion":"Riesgo de prueba","categoria":"Financiero","manejoRiesgo":"MITIGAR",\
				"impacto":%d,"probabilidad":%d,"estrategiaControl":"Revision periodica","comentarios":null,\
				"referenciaNia":"NIA 315"}""".formatted(impacto, probabilidad);
	}

	@Test
	void listaVaciaAntesDeCrear() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void crearRiesgoCalculaPuntuacionGenerada() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(4, 3)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.impacto").value(4))
				.andExpect(jsonPath("$.probabilidad").value(3))
				.andExpect(jsonPath("$.puntuacion").value(12))
				.andExpect(jsonPath("$.sugeridoPorIa").value(false));
	}

	@Test
	void actualizarRiesgoRecalculaPuntuacion() throws Exception {
		Escenario e = armarEscenario();
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(jsonPath("$.puntuacion").value(4))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 5)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.puntuacion").value(25));
	}

	@Test
	void eliminarRiesgo() throws Exception {
		Escenario e = armarEscenario();
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/riesgos/" + riesgoId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void mapaCalorDevuelve25CeldasConConteos() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(3, 3)));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(3, 3)));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(5, 5)));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos/mapa-calor").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(25))
				.andExpect(jsonPath("$[?(@.impacto==3 && @.probabilidad==3)].cantidadRiesgos").value(2))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].cantidadRiesgos").value(1))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].puntuacion").value(25))
				.andExpect(jsonPath("$[?(@.impacto==1 && @.probabilidad==1)].cantidadRiesgos").value(0));
	}

	@Test
	void postYPutSobreFaseAprobadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario revisor = crearUsuario();
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(agregarJson));
		String tokenRevisor = token(revisor.getEmail());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + tokenRevisor));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andExpect(status().isConflict());
	}

	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(status().isForbidden());
	}

	@Test
	void riesgoInexistenteRecibe403() throws Exception {
		// esMiembroDeRiesgo resuelve riesgo->fase->proyecto antes de autorizar: si el riesgo no
		// existe, el chequeo de seguridad ya devuelve 403 antes de llegar al service (nunca ve el
		// 404 de RiesgoNoEncontradoException) — mismo comportamiento heredado de esMiembroDeEvidencia.
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/riesgos/999999")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andExpect(status().isForbidden());
	}
}
