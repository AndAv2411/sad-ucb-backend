package bo.edu.ucb.saducb.modules.asunto;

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
import bo.edu.ucb.saducb.shared.ia.RagConsultaLog;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import bo.edu.ucb.saducb.shared.ia.ServicioIaFalso;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hamcrest.Matchers;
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
 * Sugerencias de asuntos clave con IA (5.1, B7c) contra el servicio de IA falso. Lo que se fija: qué se envía
 * (perfil, riesgos por puntuación, asuntos existentes) y que va enmascarado, que los cinco textos vuelven restituidos,
 * que nada se guarda y que se registra la consulta; y los rechazos antes de consultar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SugerenciaAsuntoClaveIaTest {

	private static final String PASSWORD = "clave12345";
	private static final String RAZON_SOCIAL = "Embotelladora Illimani S.A.";
	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();
	private static final String RUTA = "/ia/sugerir-asuntos-clave";
	private static final String VACIA = """
			{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""";

	@DynamicPropertySource
	static void apuntarAlServicioFalso(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.ia.url", IA::url);
		registro.add("sad-ucb.ia.timeout-respuesta", () -> "5s");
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

	@Autowired
	private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

	@Autowired
	private RagConsultaLogRepository ragConsultaLogRepository;

	private record Escenario(String token, Long proyectoId, Map<String, Long> fases) {

		Long fase(String codigo) {
			return fases.get(codigo);
		}
	}

	@BeforeEach
	void preparar() {
		IA.reiniciar();
	}

	@Test
	void enmascaraRestituyeLosCincoTextosYNoGuardaNada() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Embotelladora Illimani produce gaseosas en El Alto");
		crearRiesgo(e, "Gastos mal clasificados", 1, 2);
		crearRiesgo(e, "Inventario obsoleto de Embotelladora Illimani", 5, 5);
		crearRiesgo(e, "Corte de ventas", 4, 3);
		crearAsunto(e, "{\"titulo\":\"Continuidad de Embotelladora Illimani\"}");

		IA.responder(RUTA, 200, """
				{"sugerencias": [
				  {"titulo": "Inventarios de ENTIDAD_01", "practica_empresa": "ENTIDAD_01 no revisa la obsolescencia.",
				   "criterio_normativo": "El inventario se mide al menor valor, según ENTIDAD_01.",
				   "respuesta_auditor": "Se observará el recuento de ENTIDAD_01.", "fuente": "Asuntos Clave de Auditoria",
				   "justificacion": "Es el riesgo más alto de ENTIDAD_01 (riesgo)."},
				  {"titulo": "  ", "practica_empresa": null, "criterio_normativo": null, "respuesta_auditor": null,
				   "fuente": null, "justificacion": null},
				  {"titulo": "Corte de ventas", "practica_empresa": null, "criterio_normativo": null,
				   "respuesta_auditor": "Prueba de corte.", "fuente": null, "justificacion": null}],
				 "fragmentos": [{"documento_id": 1, "referencia": "Asuntos Clave de Auditoria", "distancia": 0.2},
				                {"documento_id": 1, "referencia": "Asuntos Clave de Auditoria", "distancia": 0.3}],
				 "respaldo": "NORMATIVO", "modelo": "ollama/llama3.1:8b", "prompt_usado": "PERFIL: ENTIDAD_01",
				 "respuesta_modelo": {}}""");

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias.length()").value(2))
				.andExpect(jsonPath("$.sugerencias[0].titulo").value("Inventarios de " + RAZON_SOCIAL))
				.andExpect(jsonPath("$.sugerencias[0].practicaEmpresa").value(RAZON_SOCIAL + " no revisa la obsolescencia."))
				.andExpect(jsonPath("$.sugerencias[0].criterioNormativo").value(Matchers.endsWith("según " + RAZON_SOCIAL + ".")))
				.andExpect(jsonPath("$.sugerencias[0].respuestaAuditor").value("Se observará el recuento de " + RAZON_SOCIAL + "."))
				.andExpect(jsonPath("$.sugerencias[0].justificacion").value(Matchers.startsWith("Es el riesgo más alto de " + RAZON_SOCIAL)))
				.andExpect(jsonPath("$.sugerencias[0].fuente").value("Asuntos Clave de Auditoria"))
				.andExpect(jsonPath("$.sugerencias[1].practicaEmpresa").value(Matchers.nullValue()))
				.andExpect(jsonPath("$.normasConsultadas.length()").value(1))
				.andExpect(jsonPath("$.respaldo").value("NORMATIVO"))
				.andExpect(jsonPath("$.fuentesConsultadas").value(Matchers.hasItems(
						"Perfil de la entidad de 1.1 y 1.2", "3 riesgos de 4.3, los de mayor nivel",
						"1 asunto clave ya registrado, para no repetirlo")));

		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContain("Illimani");
		assertThat((String) JsonPath.read(enviado, "$.perfil_entidad.actividad_principal"))
				.isEqualTo("ENTIDAD_01 produce gaseosas en El Alto");
		List<String> riesgos = JsonPath.read(enviado, "$.riesgos[*].descripcion");
		assertThat(riesgos).containsExactly("Inventario obsoleto de ENTIDAD_01", "Corte de ventas", "Gastos mal clasificados");
		assertThat((String) JsonPath.read(enviado, "$.riesgos[0].nivel")).isEqualTo("ALTO");
		assertThat((List<String>) JsonPath.read(enviado, "$.asuntos_existentes")).containsExactly("Continuidad de ENTIDAD_01");
		assertThat((Integer) JsonPath.read(enviado, "$.maximo")).isEqualTo(3);

		List<RagConsultaLog> registro = ragConsultaLogRepository.findByProyectoIdOrderByIdDesc(e.proyectoId());
		assertThat(registro).hasSize(1);
		assertThat(registro.getFirst().getTipoConsulta()).isEqualTo("SUGERENCIA_ASUNTO_CLAVE");
		assertThat(registro.getFirst().getPrompt()).doesNotContain("Illimani");

		// No se guardó nada: la 5.1 sigue con su único asunto.
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Un asunto clave puede salir solo del perfil: 4.3 vacía no impide consultar.
	@Test
	void conPerfilYSinRiesgosConsulta() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Constructora con contratos a largo plazo");
		IA.responder(RUTA, 200, VACIA);
		sugerir(e).andExpect(status().isOk());
		assertThat((List<?>) JsonPath.read(IA.peticiones(RUTA).getFirst().cuerpoComoTexto(), "$.riesgos")).isEmpty();
	}

	// V60: la guía limitada a los asuntos clave se consulta acá; lo limitado a otros usos, no.
	@Test
	void consultaLoLimitadoALosAsuntosClaveYNoLoDeOtrosUsos() throws Exception {
		Long soloAsuntos = documentoLimitadoA("[\"ASUNTOS_CLAVE\"]");
		Long soloRiesgos = documentoLimitadoA("[\"RIESGOS\"]");
		try {
			Escenario e = armar();
			escribirPerfil(e, "Constructora con contratos a largo plazo");
			IA.responder(RUTA, 200, VACIA);
			sugerir(e).andExpect(status().isOk());
			List<Number> excluidos = JsonPath.read(IA.peticiones(RUTA).getFirst().cuerpoComoTexto(), "$.excluir_documentos");
			assertThat(excluidos.stream().map(Number::longValue).toList()).contains(soloRiesgos).doesNotContain(soloAsuntos);
		} finally {
			jdbcTemplate.update("DELETE FROM diccionario_documento WHERE id IN (?, ?)", soloAsuntos, soloRiesgos);
		}
	}

	/** Un documento de la base limitado a esos usos de la IA (V60), como lo deja el administrador. */
	private Long documentoLimitadoA(String usosJson) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO diccionario_documento (categoria, nombre, url_storage, subido_por, usos_ia)
				VALUES ('DOCUMENTO', ?, 'prueba://usos', (SELECT min(id) FROM usuario), ?::jsonb) RETURNING id""", Long.class, "Limitado " + usosJson, usosJson);
	}

	// Sin perfil ni riesgos el modelo inventaría una entidad: 409 legible, y no se consulta a la IA.
	@Test
	void sinPerfilNiRiesgosDevuelve409SinConsultar() throws Exception {
		Escenario e = armar();
		sugerir(e).andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Sin datos del proyecto"));
		assertThat(IA.peticiones()).isEmpty();
	}

	// El 503 también libera la sub-fase (ConsultasIaEnCurso): la consulta siguiente no recibe "Consulta en curso".
	@Test
	void servicioCaidoDevuelve503YLiberaLaSubFase() throws Exception {
		Escenario e = armar();
		crearRiesgo(e, "Un riesgo", 3, 3);
		IA.responder(RUTA, 500, "{}");
		sugerir(e).andExpect(status().isServiceUnavailable());
		IA.responder(RUTA, 200, VACIA);
		sugerir(e).andExpect(status().isOk());
	}

	@Test
	void soloEn51YSoloParaMiembros() throws Exception {
		Escenario e = armar();
		crearRiesgo(e, "Un riesgo", 3, 3);
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.3") + "/asuntos-clave/sugerencias-ia")
						.header("Authorization", bearer(e)))
				.andExpect(status().isBadRequest());

		// Un administrador ve todo pero no escribe donde no es miembro: consultar a la IA es parte de escribir.
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave/sugerencias-ia")
						.header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave/sugerencias-ia")
						.header("Authorization", "Bearer " + token(crearUsuario(RolSistema.USUARIO).getEmail())))
				.andExpect(status().isForbidden());
		assertThat(IA.peticiones()).isEmpty();
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions sugerir(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave/sugerencias-ia")
				.header("Authorization", bearer(e)));
	}

	private void escribirPerfil(Escenario e, String actividad) throws Exception {
		mockMvc.perform(put("/api/v1/fases/" + e.fase("1.2") + "/naturaleza-entidad")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"actividadPrincipal\":\"%s\"}".formatted(actividad)))
				.andExpect(status().isOk());
	}

	private void crearRiesgo(Escenario e, String descripcion, Integer impacto, Integer probabilidad) throws Exception {
		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"descripcion\":\"%s\",\"impacto\":%s,\"probabilidad\":%s}"
								.formatted(descripcion, impacto, probabilidad)))
				.andExpect(status().isCreated());
	}

	private void crearAsunto(Escenario e, String json) throws Exception {
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content(json))
				.andExpect(status().isCreated());
	}

	private static String bearer(Escenario e) {
		return "Bearer " + e.token();
	}

	private Escenario armar() throws Exception {
		Usuario usuario = crearUsuario(RolSistema.USUARIO);
		String token = token(usuario.getEmail());
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Auditoria %s","razonSocial":"%s","fechaInicio":"2026-01-01",\
								"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1",\
								"rolCreador":"SENIOR","miembros":[]}""".formatted(UUID.randomUUID(), RAZON_SOCIAL)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(token, proyectoId, fases);
	}

	private Usuario crearUsuario(RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Sugerencias Asuntos");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(String email) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}
}
