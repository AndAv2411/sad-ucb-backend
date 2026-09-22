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
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"SENIOR","miembros":[]}"""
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

	// Un operativo puede preparar una fase que está en NULL (por iniciar) → pasa a PREPARADO.
	@Test
	void prepararTransicionValida() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
	}

	// Un usuario que no es miembro del proyecto no puede preparar la fase — 403.
	@Test
	void prepararPorNoMiembroDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// Preparar una fase que ya está en PREPARADO es una transición inválida — 409, no un no-op silencioso.
	@Test
	void prepararFaseYaPreparadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isConflict());
	}

	// Un revisor puede aprobar una fase que está PREPARADO → pasa a APROBADO.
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

	// Aprobar/observar son acciones exclusivas de revisor — un operativo que lo intenta recibe 403.
	@Test
	void aprobarPorOperativoDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
				.header("Authorization", "Bearer " + e.tokenOperativo()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isForbidden());
	}

	// No se puede aprobar una fase que nunca pasó por PREPARADO (sigue en NULL) — 409.
	@Test
	void aprobarFaseNoPreparadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isConflict());
	}

	// Observar exige comentario obligatorio — sin él, 400 antes de tocar el estado de la fase.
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

	// Observar con comentario pasa la fase a OBSERVADO (rollback); desde ahí el operativo puede volver a prepararla.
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

	// APROBADO es un estado terminal — ni preparar ni aprobar de nuevo funcionan después, ambos dan 409 (no hay "desaprobar").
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

	// No hay desbloqueo secuencial (decisión de Sprint 3, se aparta de HANDOFF.md §6): la última sub-fase (5.2)
	// se puede preparar directamente aunque ninguna de las anteriores esté aprobada.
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

	// Cada transición (preparar, aprobar) queda registrada en fase_historial (append-only) y en auditoria_log (vía AOP).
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

	// proyecto.estado se recalcula tras cada transición de fase: POR_INICIAR → EN_REVISION al preparar la primera,
	// → TERMINADO recién cuando las 11 sub-fases quedan APROBADO.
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

	// Preparar una fase notifica a los revisores del proyecto; la notificación se puede listar y marcar como leída.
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

	// --- Retirar de revisión (2026-09-22) ---------------------------------------------------------

	private void preparar(Escenario e) throws Exception {
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk());
	}

	private org.springframework.test.web.servlet.ResultActions retirar(Escenario e, String token) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/retirar").header("Authorization", "Bearer " + token));
	}

	// El caso para el que existe: se marcó preparada por error y nunca se había observado → vuelve a "Por iniciar",
	// y el proyecto deja de figurar "en revisión".
	@Test
	void retirarUnaFaseRecienPreparadaLaDevuelveAPorIniciar() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);

		retirar(e, e.tokenOperativo())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.preparadoPor").value(org.hamcrest.Matchers.nullValue()));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("POR_INICIAR"));
	}

	// Si venía de una observación, vuelve a OBSERVADO y la observación sigue a la vista: todavía no se corrigió.
	@Test
	void retirarDespuesDeUnaObservacionLaDevuelveAObservadoConSuComentario() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"comentario":"Falta el marco normativo"}"""))
				.andExpect(status().isOk());
		preparar(e);

		retirar(e, e.tokenOperativo())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("OBSERVADO"))
				.andExpect(jsonPath("$.comentarioObservacion").value("Falta el marco normativo"));
	}

	// PREPARADO → OBSERVADO también lo escribe un revisor al observar: la marca es lo que evita que el historial diga
	// que alguien la revisó.
	@Test
	void elHistorialDistingueUnRetiroDeUnaRevision() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		retirar(e, e.tokenOperativo()).andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].estadoAnterior").value("PREPARADO"))
				.andExpect(jsonPath("$[0].estadoNuevo").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$[0].retirada").value(true))
				.andExpect(jsonPath("$[1].estadoNuevo").value("PREPARADO"))
				.andExpect(jsonPath("$[1].retirada").value(false));

		assertThat(auditoriaLogRepository.findAll())
				.anyMatch(a -> "FASE_RETIRADA".equals(a.getAccion()) && e.proyectoId().equals(a.getProyectoId()));
	}

	// Es para el operativo que se equivocó: un revisor tiene aprobar y observar, no esto.
	@Test
	void retirarPorRevisorDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);

		retirar(e, e.tokenRevisor()).andExpect(status().isForbidden());
	}

	// Solo desde PREPARADO. Aprobar sigue siendo terminal: retirar no es una puerta trasera para desaprobar.
	@Test
	void retirarFueraDeRevisionDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		retirar(e, e.tokenOperativo()).andExpect(status().isConflict());

		preparar(e);
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk());

		retirar(e, e.tokenOperativo())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("No se puede retirar de revisión una fase en estado APROBADO"));
	}

	// Los revisores recibieron "espera tu revisión": se les avisa que ya no, y la sub-fase se puede volver a preparar.
	@Test
	void retirarAvisaALosRevisoresYSePuedeVolverAPreparar() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		retirar(e, e.tokenOperativo()).andExpect(status().isOk());

		String notificaciones = mockMvc.perform(
						get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(notificaciones).contains("se retiró de revisión");

		preparar(e);
	}
}
