package bo.edu.ucb.saducb.modules.fase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.common.audit.AuditoriaLogRepository;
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
class FaseControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	@Autowired
	private AuditoriaLogRepository auditoriaLogRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Fase");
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

	private record Escenario(Long proyectoId, Long faseId, String tokenOperativo, String tokenRevisor, Long revisorId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario operativo = crearUsuario();
		String tokenOperativo = token(operativo.getEmail());

		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String proyectoResponse = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + tokenOperativo)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(proyectoResponse, "$.id")).longValue();

		Usuario revisor = crearUsuario();
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenOperativo)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());
		String tokenRevisor = token(revisor.getEmail());

		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Long faseId = fases.get(0).getId();

		return new Escenario(proyectoId, faseId, tokenOperativo, tokenRevisor, revisor.getId());
	}

	@Test
	void prepararTransicionValida() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
	}

	@Test
	void prepararPorNoMiembroDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	@Test
	void prepararFaseYaPreparadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isConflict());
	}

	@Test
	void aprobarTransicionValida() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("APROBADO"));
	}

	@Test
	void aprobarPorOperativoDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isForbidden());
	}

	@Test
	void aprobarFaseNoPreparadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isConflict());
	}

	@Test
	void observarSinComentarioDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void observarYVolverAPreparar() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"comentario":"Falta justificar el criterio"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("OBSERVADO"));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
	}

	@Test
	void aprobadaEsTerminal() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
				.header("Authorization", "Bearer " + e.tokenRevisor()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isConflict());
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isConflict());
	}

	@Test
	void sinDesbloqueoSecuencialSePuedePrepararUltimaFaseDirectamente() throws Exception {
		Escenario e = armarEscenario();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId());
		Long ultimaFaseId = fases.get(fases.size() - 1).getId();

		mockMvc.perform(post("/api/v1/fases/" + ultimaFaseId + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
	}

	@Test
	void historialRegistraTransicionesYAuditoriaLog() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
				.header("Authorization", "Bearer " + e.tokenRevisor()));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].estadoNuevo").value("APROBADO"))
				.andExpect(jsonPath("$[1].estadoNuevo").value("PREPARADO"));

		long totalAuditoria = auditoriaLogRepository.count();
		assertThat(totalAuditoria).isGreaterThanOrEqualTo(2);
	}

	@Test
	void proyectoEstadoSeRecalculaAlPrepararYAlAprobarTodas() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("POR_INICIAR"));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("EN_REVISION"));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
				.header("Authorization", "Bearer " + e.tokenRevisor()));

		List<Fase> resto = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> !f.getId().equals(e.faseId()))
				.toList();
		for (Fase fase : resto) {
			mockMvc.perform(post("/api/v1/fases/" + fase.getId() + "/preparar")
					.header("Authorization", "Bearer " + e.tokenOperativo()));
			mockMvc.perform(post("/api/v1/fases/" + fase.getId() + "/aprobar")
					.header("Authorization", "Bearer " + e.tokenRevisor()));
		}

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("TERMINADO"));
	}

	@Test
	void notificacionesSeGeneranAlPrepararYSePuedenMarcarLeidas() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		String notificaciones = mockMvc.perform(
						get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(notificaciones).contains("preparada");

		Long notificacionId = ((Number) JsonPath.read(notificaciones, "$.content[0].id")).longValue();
		mockMvc.perform(patch("/api/v1/notificaciones/" + notificacionId + "/leer")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk());
	}
}
