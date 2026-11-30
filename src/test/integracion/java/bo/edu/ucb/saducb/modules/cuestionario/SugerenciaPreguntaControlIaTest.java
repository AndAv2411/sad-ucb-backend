package bo.edu.ucb.saducb.modules.cuestionario;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Preguntas de control interno sugeridas por la IA para la 3.1 (V74), contra el servicio de IA falso. Lo que se fija:
 * qué se envía (perfil, ciclo, entendimiento de la 3.2, preguntas existentes) y que va enmascarado, que vuelve
 * restituido, que nada se guarda y que se registra la consulta; que agregar una sugerencia exige justificarla y guarda
 * su procedencia; y los rechazos antes de consultar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SugerenciaPreguntaControlIaTest {

	private static final String PASSWORD = "clave12345";
	private static final String RAZON_SOCIAL = "Transportes Copacabana S.A.";
	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();
	private static final String RUTA = "/ia/sugerir-preguntas-control";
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
	private JdbcTemplate jdbcTemplate;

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
	void enmascaraRestituyeYNoGuardaNada() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Transportes Copacabana lleva carga a Oruro");
		Long ciclo = crearCiclo(e, "Compras");
		escribirEntendimiento(e, ciclo, "El gerente de Transportes Copacabana aprueba las compras.", "Se siguió una compra.");
		crearPregunta(e, ciclo, "¿Existe un registro de proveedores de Transportes Copacabana?");

		IA.responder(RUTA, 200, """
				{"sugerencias": [
				  {"pregunta": "¿Aprueba el gerente de ENTIDAD_01 cada orden de compra?", "fuente": "NIA 315",
				   "justificacion": "Las compras de ENTIDAD_01 las aprueba una sola persona (entendimiento del ciclo)."},
				  {"pregunta": "  ", "fuente": null, "justificacion": null},
				  {"pregunta": "¿Se concilian los pagos con las facturas?", "fuente": null, "justificacion": null}],
				 "fragmentos": [{"documento_id": 1, "referencia": "NIA 315", "distancia": 0.2},
				                {"documento_id": 1, "referencia": "NIA 315", "distancia": 0.3}],
				 "respaldo": "NORMATIVO", "modelo": "gemini/m", "prompt_usado": "PERFIL: ENTIDAD_01",
				 "respuesta_modelo": {}}""");

		sugerir(e, ciclo)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias.length()").value(2))
				.andExpect(jsonPath("$.sugerencias[0].pregunta").value("¿Aprueba el gerente de " + RAZON_SOCIAL + " cada orden de compra?"))
				.andExpect(jsonPath("$.sugerencias[0].justificacion").value(Matchers.startsWith("Las compras de " + RAZON_SOCIAL)))
				.andExpect(jsonPath("$.sugerencias[0].fuente").value("NIA 315"))
				.andExpect(jsonPath("$.sugerencias[1].fuente").value(Matchers.nullValue()))
				.andExpect(jsonPath("$.normasConsultadas.length()").value(1))
				.andExpect(jsonPath("$.respaldo").value("NORMATIVO"))
				.andExpect(jsonPath("$.fuentesConsultadas").value(Matchers.hasItems(
						"Perfil de la entidad de 1.1 y 1.2", "Entendimiento del ciclo en 3.2",
						"1 pregunta que el cuestionario ya tiene, para no repetirla")));

		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContain("Copacabana");
		assertThat((String) JsonPath.read(enviado, "$.ciclo")).isEqualTo("Compras");
		assertThat((String) JsonPath.read(enviado, "$.entendimiento"))
				.isEqualTo("Narrativa del proceso: El gerente de ENTIDAD_01 aprueba las compras.\n"
						+ "Prueba de recorrido: Se siguió una compra.");
		assertThat((List<String>) JsonPath.read(enviado, "$.preguntas_existentes"))
				.containsExactly("¿Existe un registro de proveedores de ENTIDAD_01?");
		assertThat((Integer) JsonPath.read(enviado, "$.maximo")).isEqualTo(5);

		List<RagConsultaLog> registro = ragConsultaLogRepository.findByProyectoIdOrderByIdDesc(e.proyectoId());
		assertThat(registro).hasSize(1);
		assertThat(registro.getFirst().getTipoConsulta()).isEqualTo("SUGERENCIA_PREGUNTA_CONTROL");
		assertThat(registro.getFirst().getPrompt()).doesNotContain("Copacabana");

		// No se guardó nada: la 3.1 sigue con su única pregunta.
		mockMvc.perform(get("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Sin ciclo, las preguntas son de la entidad: basta con el perfil, y solo se comparan las preguntas sin ciclo.
	@Test
	void sinCicloPreguntaPorLaEntidad() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Empresa de transporte de carga");
		Long ciclo = crearCiclo(e, "Ventas");
		crearPregunta(e, ciclo, "¿Se facturan todas las ventas?");
		crearPregunta(e, null, "¿Existe un código de ética?");
		IA.responder(RUTA, 200, VACIA);
		sugerir(e, null).andExpect(status().isOk());
		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat((Object) JsonPath.read(enviado, "$.ciclo")).isNull();
		assertThat((Object) JsonPath.read(enviado, "$.entendimiento")).isNull();
		assertThat((List<String>) JsonPath.read(enviado, "$.preguntas_existentes")).containsExactly("¿Existe un código de ética?");
	}

	// Sin perfil, el entendimiento del ciclo alcanza; sin ninguno de los dos, 409 legible y no se consulta.
	@Test
	void sinPerfilNiEntendimientoDevuelve409SinConsultar() throws Exception {
		Escenario e = armar();
		Long ciclo = crearCiclo(e, "Tesorería");
		sugerir(e, ciclo).andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Sin datos del proyecto"));
		sugerir(e, null).andExpect(status().isConflict());
		assertThat(IA.peticiones()).isEmpty();

		escribirEntendimiento(e, ciclo, "El cajero deposita a diario.", null);
		IA.responder(RUTA, 200, VACIA);
		sugerir(e, ciclo).andExpect(status().isOk());
	}

	// V60: lo limitado a las preguntas de control se consulta acá; lo limitado a otros usos, no.
	@Test
	void consultaLoLimitadoALasPreguntasYNoLoDeOtrosUsos() throws Exception {
		Long soloPreguntas = documentoLimitadoA("[\"PREGUNTAS_CONTROL\"]");
		Long soloRiesgos = documentoLimitadoA("[\"RIESGOS\"]");
		try {
			Escenario e = armar();
			escribirPerfil(e, "Empresa de transporte de carga");
			IA.responder(RUTA, 200, VACIA);
			sugerir(e, null).andExpect(status().isOk());
			List<Number> excluidos = JsonPath.read(IA.peticiones(RUTA).getFirst().cuerpoComoTexto(), "$.excluir_documentos");
			assertThat(excluidos.stream().map(Number::longValue).toList()).contains(soloRiesgos).doesNotContain(soloPreguntas);
		} finally {
			jdbcTemplate.update("DELETE FROM diccionario_documento WHERE id IN (?, ?)", soloPreguntas, soloRiesgos);
		}
	}

	// Agregar una sugerencia exige la justificación y guarda la procedencia; editar no la borra.
	@Test
	void agregarUnaSugerenciaExigeJustificarlaYGuardaSuProcedencia() throws Exception {
		Escenario e = armar();
		Long ciclo = crearCiclo(e, "Compras");
		String sugerida = """
				{"cicloId": %d, "texto": "¿Se aprueban las compras por escrito?", "sugeridoPorIa": true,
				 "fuente": "NIA 315", "justificacionAceptacion": %s}""";
		mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content(sugerida.formatted(ciclo, "\"ok\"")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("justificacionAceptacion")));

		String creada = mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content(sugerida.formatted(ciclo, "\"Las compras grandes no tienen control.\"")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.fuente").value("NIA 315"))
				.andExpect(jsonPath("$.justificacionAceptacion").value("Las compras grandes no tienen control."))
				.andExpect(jsonPath("$.estado").value("PENDIENTE"))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(creada, "$.id")).longValue();
		String version = JsonPath.read(creada, "$.version");

		mockMvc.perform(put("/api/v1/preguntas-cuestionario/" + id)
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"texto\": \"¿Se aprueban por escrito todas las compras?\", \"version\": \"%s\"}".formatted(version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.fuente").value("NIA 315"))
				.andExpect(jsonPath("$.justificacionAceptacion").value("Las compras grandes no tienen control."));

		// Una escrita a mano no lleva marca ni justificación, aunque vengan.
		mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cicloId\": %d, \"texto\": \"¿Se numeran las órdenes?\", \"fuente\": \"X\", \"justificacionAceptacion\": \"no debería quedar\"}"
								.formatted(ciclo)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(false))
				.andExpect(jsonPath("$.fuente").value(Matchers.nullValue()))
				.andExpect(jsonPath("$.justificacionAceptacion").value(Matchers.nullValue()));

		assertThat(jdbcTemplate.queryForObject("""
				SELECT count(*) FROM actividad_proyecto
				WHERE proyecto_id = ? AND tipo = 'SUGERENCIA_IA_ACEPTADA' AND detalle->>'que' = 'PREGUNTA_CONTROL'""",
				Integer.class, e.proyectoId())).isEqualTo(1);
		// Una entrada por pregunta: la de la IA no figura además como «escrita»; la escrita a mano, sí.
		assertThat(jdbcTemplate.queryForObject(
				"SELECT count(*) FROM actividad_proyecto WHERE proyecto_id = ? AND tipo = 'PREGUNTA_ESCRITA'",
				Integer.class, e.proyectoId())).isEqualTo(1);
	}

	// El 503 también libera la sub-fase (ConsultasIaEnCurso): la consulta siguiente no recibe "Consulta en curso".
	@Test
	void servicioCaidoDevuelve503YLiberaLaSubFase() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Empresa de transporte de carga");
		IA.responder(RUTA, 500, "{}");
		sugerir(e, null).andExpect(status().isServiceUnavailable());
		IA.responder(RUTA, 200, VACIA);
		sugerir(e, null).andExpect(status().isOk());
	}

	@Test
	void soloEn31ConCiclosPropiosYSoloParaMiembros() throws Exception {
		Escenario e = armar();
		escribirPerfil(e, "Empresa de transporte de carga");
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/preguntas-cuestionario/sugerencias-ia")
						.header("Authorization", bearer(e)))
				.andExpect(status().isBadRequest());

		Escenario otro = armar();
		Long cicloAjeno = crearCiclo(otro, "Ventas");
		sugerir(e, cicloAjeno).andExpect(status().isBadRequest());

		// Un administrador ve todo pero no escribe donde no es miembro: consultar a la IA es parte de escribir.
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario/sugerencias-ia")
						.header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario/sugerencias-ia")
						.header("Authorization", "Bearer " + token(crearUsuario(RolSistema.USUARIO).getEmail())))
				.andExpect(status().isForbidden());
		assertThat(IA.peticiones()).isEmpty();
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions sugerir(Escenario e, Long cicloId) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario/sugerencias-ia")
				.header("Authorization", bearer(e))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"cicloId\": %s}".formatted(cicloId)));
	}

	private void escribirPerfil(Escenario e, String actividad) throws Exception {
		mockMvc.perform(put("/api/v1/fases/" + e.fase("1.2") + "/naturaleza-entidad")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"actividadPrincipal\":\"%s\"}".formatted(actividad)))
				.andExpect(status().isOk());
	}

	private Long crearCiclo(Escenario e, String nombre) throws Exception {
		String r = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"%s\"}".formatted(nombre)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(r, "$.id")).longValue();
	}

	private void escribirEntendimiento(Escenario e, Long ciclo, String narrativa, String recorrido) throws Exception {
		mockMvc.perform(put("/api/v1/fases/" + e.fase("3.2") + "/flujogramas/" + ciclo + "/entendimiento")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"narrativaProceso\": %s, \"pruebaRecorrido\": %s}"
								.formatted(json(narrativa), json(recorrido))))
				.andExpect(status().isOk());
	}

	private void crearPregunta(Escenario e, Long ciclo, String texto) throws Exception {
		mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cicloId\": %s, \"texto\": %s}".formatted(ciclo, json(texto))))
				.andExpect(status().isCreated());
	}

	private static String json(String texto) {
		return texto == null ? "null" : "\"" + texto.replace("\"", "\\\"") + "\"";
	}

	/** Un documento de la base limitado a esos usos de la IA (V60), como lo deja el administrador. */
	private Long documentoLimitadoA(String usosJson) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO diccionario_documento (categoria, nombre, url_storage, subido_por, usos_ia)
				VALUES ('DOCUMENTO', ?, 'prueba://usos', (SELECT min(id) FROM usuario), ?::jsonb) RETURNING id""",
				Long.class, "Limitado " + usosJson, usosJson);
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
		usuario.setNombre("Usuario Sugerencias Preguntas");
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
