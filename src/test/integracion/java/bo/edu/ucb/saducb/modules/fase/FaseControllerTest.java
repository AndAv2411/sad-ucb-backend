package bo.edu.ucb.saducb.modules.fase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

	private record Escenario(
			Long proyectoId, Long faseId, String tokenOperativo, String tokenRevisor, Long revisorId, String tokenSocio) {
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

		// V37: el socio aprueba lo que el revisor revisó.
		Usuario socio = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenOperativo)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())))
				.andExpect(status().isCreated());

		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Long faseId = fases.get(0).getId();

		return new Escenario(proyectoId, faseId, tokenOperativo, tokenRevisor, revisor.getId(), token(socio.getEmail()));
	}

	private org.springframework.test.web.servlet.ResultActions transicion(Long faseId, String accion, String token)
			throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + faseId + "/" + accion).header("Authorization", "Bearer " + token));
	}

	/** Las tres firmas en orden: elabora el operativo, revisa el gerente, aprueba el socio. */
	private void aprobarCompleta(Escenario e, Long faseId) throws Exception {
		transicion(faseId, "preparar", e.tokenOperativo()).andExpect(status().isOk());
		transicion(faseId, "revisar", e.tokenRevisor()).andExpect(status().isOk());
		transicion(faseId, "aprobar", e.tokenSocio()).andExpect(status().isOk());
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

	// Las tres firmas (V37): elaborado → revisado (gerente) → aprobado (socio), cada una con su nombre.
	@Test
	void aprobarTransicionValida() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo()).andExpect(status().isOk());

		transicion(e.faseId(), "revisar", e.tokenRevisor())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("REVISADO"))
				.andExpect(jsonPath("$.revisadoPor").value(e.revisorId()))
				.andExpect(jsonPath("$.revisadoPorNombre").isNotEmpty());

		transicion(e.faseId(), "aprobar", e.tokenSocio())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("APROBADO"))
				.andExpect(jsonPath("$.preparadoPorNombre").isNotEmpty())
				.andExpect(jsonPath("$.revisadoPorNombre").isNotEmpty())
				.andExpect(jsonPath("$.aprobadoPorNombre").isNotEmpty())
				.andExpect(jsonPath("$.aprobadoEn").isNotEmpty());
	}

	// Cada firma es de su rol (V37): un operativo no revisa ni aprueba, y el revisor no aprueba.
	@Test
	void cadaFirmaEsDeSuRol() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		transicion(e.faseId(), "revisar", e.tokenOperativo()).andExpect(status().isForbidden());
		transicion(e.faseId(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		transicion(e.faseId(), "aprobar", e.tokenRevisor()).andExpect(status().isForbidden());
		transicion(e.faseId(), "aprobar", e.tokenOperativo()).andExpect(status().isForbidden());
	}

	// El socio también revisa (pedido del autor, 2026-09-30): responde por todo el encargo. Si revisa y aprueba la misma
	// sub-fase, las dos firmas quedan a su nombre, a la vista; y puede deshacer su revisión como un gerente.
	@Test
	void elSocioRevisaYPuedeAprobarLoQueReviso() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());

		transicion(e.faseId(), "revisar", e.tokenSocio()).andExpect(status().isOk());
		transicion(e.faseId(), "deshacer-revision", e.tokenSocio())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
		transicion(e.faseId(), "revisar", e.tokenSocio()).andExpect(status().isOk());
		String socio = JsonPath.read(transicion(e.faseId(), "aprobar", e.tokenSocio())
						.andExpect(status().isOk())
						.andExpect(jsonPath("$.estado").value("APROBADO"))
						.andReturn()
						.getResponse()
						.getContentAsString(),
				"$.aprobadoPorNombre");
		mockMvc.perform(get("/api/v1/fases/" + e.faseId()).header("Authorization", "Bearer " + e.tokenSocio()))
				.andExpect(jsonPath("$.revisadoPorNombre").value(socio));
	}

	// Sin gerente ni supervisor, "espera tu revisión" le llega al socio: es quien va a revisar. Con un revisor, no:
	// al socio le llega recién "espera tu aprobación".
	@Test
	void sinGerenteNiSupervisorElAvisoDeRevisionLeLlegaAlSocio() throws Exception {
		Escenario conRevisor = armarEscenario();
		transicion(conRevisor.faseId(), "preparar", conRevisor.tokenOperativo());
		assertThat(notificacionesDe(conRevisor.tokenSocio())).doesNotContain("fue preparada y espera tu revisión");

		Escenario sinRevisor = armarEscenario();
		mockMvc.perform(delete("/api/v1/proyectos/" + sinRevisor.proyectoId() + "/miembros/" + sinRevisor.revisorId())
						.header("Authorization", "Bearer " + sinRevisor.tokenSocio()))
				.andExpect(status().isNoContent());
		transicion(sinRevisor.faseId(), "preparar", sinRevisor.tokenOperativo());
		assertThat(notificacionesDe(sinRevisor.tokenSocio())).contains("fue preparada y espera tu revisión");
	}

	private String notificacionesDe(String token) throws Exception {
		return mockMvc.perform(get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + token))
				.andReturn()
				.getResponse()
				.getContentAsString();
	}

	// Aprobar exige que esté revisada: el socio no se salta la revisión (V37).
	@Test
	void aprobarSinRevisarDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		transicion(e.faseId(), "aprobar", e.tokenSocio())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("No se puede aprobar una fase en estado PREPARADO"));
	}

	// Quien elaboró puede revisar (decisión del usuario, 2026-09-30): lo deja claro que las dos firmas tienen su nombre.
	@Test
	void quienElaboroPuedeRevisarYQuedanLasDosFirmasConSuNombre() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenRevisor()).andExpect(status().isOk());
		transicion(e.faseId(), "revisar", e.tokenRevisor())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.preparadoPor").value(e.revisorId()))
				.andExpect(jsonPath("$.revisadoPor").value(e.revisorId()));
	}

	// Deshacer la revisión (V37): el revisor la devuelve a Preparado; el operativo no puede, y fuera de REVISADO es 409.
	@Test
	void deshacerLaRevisionLaDevuelveAPreparado() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "deshacer-revision", e.tokenRevisor()).andExpect(status().isConflict());
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		transicion(e.faseId(), "revisar", e.tokenRevisor());
		transicion(e.faseId(), "deshacer-revision", e.tokenOperativo()).andExpect(status().isForbidden());

		transicion(e.faseId(), "deshacer-revision", e.tokenRevisor())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"))
				.andExpect(jsonPath("$.revisadoPor").value(org.hamcrest.Matchers.nullValue()));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial").header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$[0].estadoAnterior").value("REVISADO"))
				.andExpect(jsonPath("$[0].estadoNuevo").value("PREPARADO"))
				.andExpect(jsonPath("$[0].retirada").value(true));
	}

	// El socio también observa, y desde REVISADO (V37). Quien observó queda en su propia firma.
	@Test
	void elSocioObservaUnaFaseRevisada() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		transicion(e.faseId(), "revisar", e.tokenRevisor());
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + e.tokenSocio())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"comentario\":\"Falta el sustento del saldo\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("OBSERVADO"))
				.andExpect(jsonPath("$.observadoPorNombre").isNotEmpty())
				.andExpect(jsonPath("$.revisadoPor").value(org.hamcrest.Matchers.nullValue()));
	}

	// Revisar avisa al socio (V37): es quien tiene que actuar.
	@Test
	void revisarAvisaAlSocio() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		transicion(e.faseId(), "revisar", e.tokenRevisor());
		String notificaciones = mockMvc.perform(
						get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + e.tokenSocio()))
				.andReturn().getResponse().getContentAsString();
		assertThat(notificaciones).contains("fue revisada y espera tu aprobación");
	}

	// Cada notificación dice quién hizo la acción (V44, 2026-10-02): la del socio la firma el revisor que revisó.
	@Test
	void laNotificacionDiceQuienHizoLaAccion() throws Exception {
		Escenario e = armarEscenario();
		transicion(e.faseId(), "preparar", e.tokenOperativo());
		String revisor = JsonPath.read(
				transicion(e.faseId(), "revisar", e.tokenRevisor()).andReturn().getResponse().getContentAsString(),
				"$.revisadoPorNombre");
		java.util.List<java.util.Map<String, Object>> avisos = JsonPath.read(notificacionesDe(e.tokenSocio()), "$.content");
		assertThat(avisos)
				.filteredOn(n -> String.valueOf(n.get("mensaje")).contains("espera tu aprobación"))
				.singleElement()
				.satisfies(n -> {
					assertThat(n.get("actorNombre")).isEqualTo(revisor);
					assertThat(n.get("actorId")).isNotNull();
				});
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
		transicion(e.faseId(), "aprobar", e.tokenSocio()).andExpect(status().isConflict());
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
		aprobarCompleta(e, e.faseId());

		transicion(e.faseId(), "preparar", e.tokenOperativo()).andExpect(status().isConflict());
		transicion(e.faseId(), "aprobar", e.tokenSocio()).andExpect(status().isConflict());
		transicion(e.faseId(), "deshacer-revision", e.tokenRevisor()).andExpect(status().isConflict());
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
		aprobarCompleta(e, e.faseId());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].estadoNuevo").value("APROBADO"))
				.andExpect(jsonPath("$[1].estadoNuevo").value("REVISADO"))
				.andExpect(jsonPath("$[2].estadoNuevo").value("PREPARADO"))
				// V37: el historial dice quién, sin que la pantalla lo busque.
				.andExpect(jsonPath("$[0].usuarioNombre").isNotEmpty());

		assertThat(auditoriaLogRepository.findAll())
				.anyMatch(a -> "FASE_REVISADA".equals(a.getAccion()) && e.proyectoId().equals(a.getProyectoId()));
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

		transicion(e.faseId(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("EN_REVISION"));
		transicion(e.faseId(), "aprobar", e.tokenSocio()).andExpect(status().isOk());

		List<Fase> resto = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> !f.getId().equals(e.faseId()))
				.toList();
		for (Fase fase : resto) {
			aprobarCompleta(e, fase.getId());
		}

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("TERMINADO"));
	}

	// V36 (auditoría, 2026-09-30): la fase 5 queda en tres sub-fases, con el programa al final.
	@Test
	void unProyectoNuevoTieneLasDoceSubFasesConLaFase5Reordenada() throws Exception {
		Escenario e = armarEscenario();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId());
		assertThat(fases).hasSize(12);
		assertThat(fases.subList(9, 12)).extracting(Fase::getCodigo, Fase::getNombre).containsExactly(
				org.assertj.core.groups.Tuple.tuple("5.1", "Asuntos clave de auditoría"),
				org.assertj.core.groups.Tuple.tuple("5.2", "Memorando de Planificación de Auditoría General (MPA)"),
				org.assertj.core.groups.Tuple.tuple("5.3", "Planificación detallada"));
	}

	// Pedido de auditoría (2026-09-30): el revisor avisa al equipo lo que falta preparar. La que ya está en revisión
	// no figura: ahí el que debe es el revisor.
	@Test
	void elRecordatorioAvisaALosOperativosLasSubFasesSinPreparar() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		String codigoEnRevision = faseRepository.findById(e.faseId()).orElseThrow().getCodigo();

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/recordatorio")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.avisados").value(1))
				.andExpect(jsonPath("$.fasesPendientes.length()").value(11))
				.andExpect(jsonPath("$.fasesPendientes[?(@ == '" + codigoEnRevision + "')]").isEmpty());

		String notificaciones = mockMvc.perform(
						get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + e.tokenOperativo()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(notificaciones).contains("Recordatorio de ").contains("faltan preparar las sub-fases");
	}

	@Test
	void elRecordatorioEsSoloDelRevisor() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/recordatorio")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isForbidden());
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

	// El caso para el que existe: se marcó preparada por error y nunca se había observado → vuelve a "En proceso" (V41;
	// antes, a "Por iniciar": ya se trabajó en ella), y el proyecto deja de figurar "en revisión".
	@Test
	void retirarUnaFaseRecienPreparadaLaDevuelveAEnProceso() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);

		retirar(e, e.tokenOperativo())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"))
				.andExpect(jsonPath("$.preparadoPor").value(org.hamcrest.Matchers.nullValue()));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"));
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
				.andExpect(jsonPath("$[0].estadoNuevo").value("EN_PROCESO"))
				.andExpect(jsonPath("$[0].retirada").value(true))
				.andExpect(jsonPath("$[1].estadoNuevo").value("PREPARADO"))
				.andExpect(jsonPath("$[1].retirada").value(false));

		assertThat(auditoriaLogRepository.findAll())
				.anyMatch(a -> "FASE_RETIRADA".equals(a.getAccion()) && e.proyectoId().equals(a.getProyectoId()));
	}

	// Desde V37 cualquier miembro elabora, así que cualquier miembro retira; alguien ajeno al proyecto, no.
	@Test
	void retirarLoPuedeCualquierMiembroPeroNoUnAjeno() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		retirar(e, token(crearUsuario().getEmail())).andExpect(status().isForbidden());
		retirar(e, e.tokenRevisor()).andExpect(status().isOk());
	}

	// Solo desde PREPARADO. Aprobar sigue siendo terminal: retirar no es una puerta trasera para desaprobar.
	@Test
	void retirarFueraDeRevisionDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		retirar(e, e.tokenOperativo()).andExpect(status().isConflict());

		preparar(e);
		transicion(e.faseId(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		// Revisada, la devuelve el revisor (deshacer la revisión), no quien la elaboró.
		retirar(e, e.tokenOperativo())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("No se puede retirar de revisión una fase en estado REVISADO"));

		transicion(e.faseId(), "aprobar", e.tokenSocio()).andExpect(status().isOk());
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

	// --- En proceso (V41) ---------------------------------------------------------------------------------------

	private static final String ENTORNO = """
			{"sectorEconomico":"Retail","marcoRegulatorio":null,"marcoNormativo":null,\
			"factoresEconomicosActuales":null,"objetivosEstrategias":null,"competidores":[]}""";

	private org.springframework.test.web.servlet.ResultActions guardarEntorno(Escenario e, String token) throws Exception {
		return mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(ENTORNO));
	}

	// Pedido del autor: guardar sin marcar "Preparado" ya no deja la sub-fase en "Por iniciar". El historial dice quién
	// la empezó, y el proyecto también pasa a "en proceso".
	@Test
	void elPrimerGuardadoLaPasaDePorIniciarAEnProceso() throws Exception {
		Escenario e = armarEscenario();

		guardarEntorno(e, e.tokenOperativo()).andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"));
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].estadoAnterior").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$[0].estadoNuevo").value("EN_PROCESO"))
				.andExpect(jsonPath("$[0].usuarioNombre").isNotEmpty());
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"));

		// Guardar otra vez no repite la entrada: el historial registra cambios de estado, no cada guardado.
		guardarEntorno(e, e.tokenOperativo()).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/historial")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Desde "En proceso" se prepara igual que desde "Por iniciar".
	@Test
	void desdeEnProcesoSePrepara() throws Exception {
		Escenario e = armarEscenario();
		guardarEntorno(e, e.tokenOperativo()).andExpect(status().isOk());

		transicion(e.faseId(), "preparar", e.tokenOperativo())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PREPARADO"));
	}

	// Una observada sigue observada al guardar la corrección: la observación tiene que quedar a la vista hasta que se
	// vuelva a preparar.
	@Test
	void unaObservadaSigueObservadaAlGuardar() throws Exception {
		Escenario e = armarEscenario();
		preparar(e);
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"comentario\":\"Falta el marco normativo\"}"))
				.andExpect(status().isOk());

		guardarEntorno(e, e.tokenOperativo()).andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$.estado").value("OBSERVADO"))
				.andExpect(jsonPath("$.comentarioObservacion").value("Falta el marco normativo"));
	}

	// Lo que no se puede guardar tampoco la deja en proceso: va en la misma transacción que el guardado.
	@Test
	void unGuardadoRechazadoNoLaDejaEnProceso() throws Exception {
		Escenario e = armarEscenario();
		Long faseTiempo = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> "2.2".equals(f.getCodigo()))
				.findFirst()
				.orElseThrow()
				.getId();

		mockMvc.perform(put("/api/v1/fases/" + faseTiempo + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.tokenOperativo())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"presupuesto":null,"moneda":null,"fechaInicio":"2026-06-30","fechaFin":"2026-01-01",\
								"sucursales":[],"entregables":[]}"""))
				.andExpect(status().isBadRequest());

		assertThat(faseRepository.findById(faseTiempo).orElseThrow().getEstado()).isNull();
	}

	// El recordatorio también cuenta las que están en proceso: falta prepararlas.
	@Test
	void elRecordatorioCuentaLasEnProceso() throws Exception {
		Escenario e = armarEscenario();
		guardarEntorno(e, e.tokenOperativo()).andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/recordatorio")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fasesPendientes", org.hamcrest.Matchers.hasItem("1.1")));
	}
}
