package bo.edu.ucb.saducb.modules.programa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
 * Sugerencias de procedimientos con IA (5.3) contra el servicio de IA falso. Lo que se fija: qué riesgos se consultan
 * y en qué orden, que salen enmascarados y vuelven restituidos, que una sugerencia para un riesgo no enviado se
 * descarta, y que nada se guarda.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SugerenciaProcedimientoIaTest {

	private static final String PASSWORD = "clave12345";
	private static final String RAZON_SOCIAL = "Distribuidora Illimani S.R.L.";
	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();
	private static final String RUTA = "/ia/sugerir-procedimientos";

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
	private RagConsultaLogRepository ragConsultaLogRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private record Escenario(String token, Long proyectoId, Map<String, Long> fases) {

		Long fase(String codigo) {
			return fases.get(codigo);
		}
	}

	@BeforeEach
	void preparar() {
		IA.reiniciar();
	}

	// Cinco riesgos y un tope de cuatro: van primero los que no tienen procedimientos, y entre ellos los de mayor
	// puntuación. El de 25 ya tiene uno, así que queda fuera aunque sea el más alto.
	@Test
	void priorizaEnmascaraRestituyeYNoGuardaNada() throws Exception {
		Escenario e = armar();
		Long cubierto = crearRiesgo(e, "Inventario obsoleto", 5, 5);
		Long alto = crearRiesgo(e, "Ventas de Distribuidora Illimani sin respaldo", 5, 4);
		Long moderado = crearRiesgo(e, "Corte de facturación", 4, 3);
		Long bajo = crearRiesgo(e, "Gastos mal clasificados", 1, 2);
		Long sinValorar = crearRiesgo(e, "Riesgo sin valorar", null, null);
		crearProcedimiento(e, "Conteo físico del inventario", cubierto);

		IA.responder(RUTA, 200, """
				{"sugerencias": [
				  {"riesgo_id": %d, "procedimiento": "Confirmar saldos de clientes de ENTIDAD_01", "asercion": "EXISTENCIA",
				   "referencia_nia": "NIA 330", "justificacion": "ENTIDAD_01 no confirma saldos."},
				  {"riesgo_id": 999999999, "procedimiento": "Para un riesgo que no se envió", "asercion": "CORTE",
				   "referencia_nia": null, "justificacion": null},
				  {"riesgo_id": %d, "procedimiento": "Prueba de corte", "asercion": "INVENTADA",
				   "referencia_nia": null, "justificacion": null}],
				 "fragmentos": [{"documento_id": 1, "referencia": "NIA 330", "distancia": 0.2}],
				 "modelo": "ollama/llama3.1:8b", "prompt_usado": "RIESGOS: [R1] Ventas de ENTIDAD_01", "respuesta_modelo": {}}"""
				.formatted(alto, moderado));

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias.length()").value(2))
				.andExpect(jsonPath("$.sugerencias[0].procedimiento").value("Confirmar saldos de clientes de " + RAZON_SOCIAL))
				.andExpect(jsonPath("$.sugerencias[0].justificacion").value(RAZON_SOCIAL + " no confirma saldos."))
				.andExpect(jsonPath("$.sugerencias[0].riesgoDescripcion").value("Ventas de Distribuidora Illimani sin respaldo"))
				.andExpect(jsonPath("$.sugerencias[0].aserciones[0]").value("EXISTENCIA"))
				.andExpect(jsonPath("$.sugerencias[1].aserciones").isEmpty())
				.andExpect(jsonPath("$.riesgosConsultados.length()").value(4))
				.andExpect(jsonPath("$.riesgosSinConsultar").value(1));

		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContain("Illimani").contains("Ventas de ENTIDAD_01 sin respaldo");
		List<Integer> ids = JsonPath.read(enviado, "$.riesgos[*].id");
		assertThat(ids.stream().map(Integer::longValue).toList()).containsExactly(alto, moderado, bajo, sinValorar);
		assertThat(enviado).contains("Conteo físico del inventario");
		assertThat((String) JsonPath.read(enviado, "$.riesgos[0].nivel")).isEqualTo("ALTO");

		List<RagConsultaLog> registro = ragConsultaLogRepository.findByProyectoIdOrderByIdDesc(e.proyectoId());
		assertThat(registro).hasSize(1);
		assertThat(registro.getFirst().getTipoConsulta()).isEqualTo("SUGERENCIA_PROCEDIMIENTO");

		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Lo que el equipo ya decidió sobre el riesgo en 4.3 —detección aceptada, estrategia, comentarios— viaja con él,
	// enmascarado: es lo que más cambia qué procedimiento conviene (2026-09-29).
	// V60: los documentos limitados a otros usos de la IA no se consultan para el programa.
	@Test
	void noConsultaLosDocumentosLimitadosAOtrosUsos() throws Exception {
		Long soloAsuntos = documentoLimitadoA("[\"ASUNTOS_CLAVE\"]");
		try {
			Escenario e = armar();
			crearRiesgo(e, "Cartera incobrable", 5, 4);
			IA.responder(RUTA, 200, """
					{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""");
			sugerir(e).andExpect(status().isOk());
			List<Number> excluidos = JsonPath.read(IA.peticiones(RUTA).getFirst().cuerpoComoTexto(), "$.excluir_documentos");
			assertThat(excluidos.stream().map(Number::longValue).toList()).contains(soloAsuntos);
		} finally {
			jdbcTemplate.update("DELETE FROM diccionario_documento WHERE id = ?", soloAsuntos);
		}
	}

	/** Un documento de la base limitado a esos usos de la IA (V60), como lo deja el administrador. */
	private Long documentoLimitadoA(String usosJson) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO diccionario_documento (categoria, nombre, url_storage, subido_por, usos_ia)
				VALUES ('DOCUMENTO', ?, 'prueba://usos', (SELECT min(id) FROM usuario), ?::jsonb) RETURNING id""", Long.class, "Limitado " + usosJson, usosJson);
	}

	@Test
	void cadaRiesgoLlevaSuDeteccionYSuEstrategia() throws Exception {
		Escenario e = armar();
		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"descripcion":"Cartera incobrable","impacto":5,"probabilidad":4,"riesgoControl":"ALTO",\
								"riesgoDeteccion":"BAJO","estrategiaControl":"Confirmar saldos con clientes de Distribuidora Illimani",\
								"comentarios":"El gerente no concilia"}"""))
				.andExpect(status().isCreated());
		IA.responder(RUTA, 200, """
				{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""");

		sugerir(e).andExpect(status().isOk()).andExpect(jsonPath("$.fuentesConsultadas").isArray());

		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat((String) JsonPath.read(enviado, "$.riesgos[0].deteccion")).isEqualTo("BAJO");
		assertThat((String) JsonPath.read(enviado, "$.riesgos[0].estrategia"))
				.isEqualTo("Confirmar saldos con clientes de ENTIDAD_01");
		assertThat((String) JsonPath.read(enviado, "$.riesgos[0].comentarios")).isEqualTo("El gerente no concilia");
		assertThat(enviado).contains("\"contexto\"").doesNotContain("Illimani");
	}

	// Ciclo o cuenta (V52): la sugerencia de un riesgo con ciclo va en ese ciclo y no trae cuenta, aunque la IA la dé;
	// la de un riesgo sin ciclo trae la cuenta que propuso la IA, restituida.
	@Test
	void laCuentaSoloVieneParaUnRiesgoSinCiclo() throws Exception {
		Escenario e = armar();
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ventas y cobranzas\"}"))
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(ciclo, "$.id")).longValue();
		String conCiclo = mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"descripcion\":\"Cartera incobrable\",\"impacto\":5,\"probabilidad\":5,\"cicloId\":%d}"
								.formatted(cicloId)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long riesgoConCiclo = ((Number) JsonPath.read(conCiclo, "$.id")).longValue();
		Long riesgoSinCiclo = crearRiesgo(e, "Provisiones subestimadas", 4, 4);

		IA.responder(RUTA, 200, """
				{"sugerencias": [
				  {"riesgo_id": %d, "procedimiento": "Analizar la antigüedad de la cartera", "asercion": "VALORACION",
				   "cuenta": "Clientes", "referencia_nia": null, "justificacion": null},
				  {"riesgo_id": %d, "procedimiento": "Recalcular la provisión", "asercion": "VALORACION",
				   "cuenta": "  Provisiones   de ENTIDAD_01 ", "referencia_nia": null, "justificacion": null}],
				 "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}"""
				.formatted(riesgoConCiclo, riesgoSinCiclo));

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias[0].cicloId").value(cicloId))
				.andExpect(jsonPath("$.sugerencias[0].cuenta").value(Matchers.nullValue()))
				.andExpect(jsonPath("$.sugerencias[1].cicloId").value(Matchers.nullValue()))
				.andExpect(jsonPath("$.sugerencias[1].cuenta").value("Provisiones de " + RAZON_SOCIAL));
	}

	// Sin base de conocimientos sugiere igual y lo dice (2026-10-08); y los asuntos clave de la 5.1 viajan en el contexto,
	// enmascarados, porque los procedimientos son la respuesta del auditor a ellos.
	@Test
	void sinBaseSugiereIgualYLosAsuntosClaveVanEnElContexto() throws Exception {
		Escenario e = armar();
		crearRiesgo(e, "Ventas sin respaldo", 4, 4);
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"titulo":"Ingresos de Distribuidora Illimani","practicaEmpresa":"Reconoce al facturar.",\
								"respuestaAuditor":"Prueba de corte."}"""))
				.andExpect(status().isCreated());
		IA.responder(RUTA, 200, """
				{"sugerencias": [], "fragmentos": [], "respaldo": "BASE_VACIA", "modelo": "m", "prompt_usado": "p",
				 "respuesta_modelo": {}}""");

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.respaldo").value("BASE_VACIA"))
				.andExpect(jsonPath("$.fuentesConsultadas").value(org.hamcrest.Matchers.hasItem("1 asunto clave de 5.1")));
		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat((String) JsonPath.read(enviado, "$.contexto.asuntos_clave[0].titulo")).isEqualTo("Ingresos de ENTIDAD_01");
		assertThat((String) JsonPath.read(enviado, "$.contexto.asuntos_clave[0].respuesta_auditor")).isEqualTo("Prueba de corte.");
		assertThat(enviado).doesNotContain("Illimani");
	}

	// Un muestreo de 4.2 recién creado, todavía sin tamaño, no rompe la consulta (2026-10-08: daba 500 en todas las
	// sugerencias de la 5.3 por desempaquetar un null).
	@Test
	void unMuestreoSinTamanoTodaviaNoRompeLaConsulta() throws Exception {
		Escenario e = armar();
		crearRiesgo(e, "Un riesgo", 3, 3);
		jdbcTemplate.update("INSERT INTO muestreo (fase_id, nombre) VALUES (?, 'Cartera de clientes')", e.fase("4.2"));
		IA.responder(RUTA, 200, """
				{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""");
		sugerir(e).andExpect(status().isOk());
		String enviado = IA.peticiones(RUTA).getFirst().cuerpoComoTexto();
		assertThat((String) JsonPath.read(enviado, "$.contexto.muestreos[0].cuenta_examinada")).isEqualTo("Cartera de clientes");
	}

	// Sin riesgos en 4.3 no hay a qué responder: 409 legible, y no se consulta a la IA.
	@Test
	void sinRiesgosEvaluadosDevuelve409() throws Exception {
		Escenario e = armar();
		sugerir(e).andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Sin riesgos evaluados"));
		assertThat(IA.peticiones()).isEmpty();
	}

	// El 503 también libera la sub-fase (ConsultasIaEnCurso): la consulta siguiente no recibe "Consulta en curso".
	@Test
	void servicioCaidoDevuelve503YLiberaLaSubFase() throws Exception {
		Escenario e = armar();
		crearRiesgo(e, "Un riesgo", 3, 3);
		IA.responder(RUTA, 500, "{}");
		sugerir(e).andExpect(status().isServiceUnavailable());
		IA.responder(RUTA, 200, """
				{"sugerencias": [], "fragmentos": [], "modelo": "m", "prompt_usado": "p", "respuesta_modelo": {}}""");
		sugerir(e).andExpect(status().isOk());
	}

	@Test
	void soloEn51() throws Exception {
		Escenario e = armar();
		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/procedimientos/sugerencias-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
		assertThat(IA.peticiones()).isEmpty();
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions sugerir(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("5.3") + "/procedimientos/sugerencias-ia")
				.header("Authorization", "Bearer " + e.token()));
	}

	private Long crearRiesgo(Escenario e, String descripcion, Integer impacto, Integer probabilidad) throws Exception {
		String cuerpo = mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"descripcion\":\"%s\",\"impacto\":%s,\"probabilidad\":%s}"
								.formatted(descripcion, impacto, probabilidad)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
	}

	private void crearProcedimiento(Escenario e, String texto, Long riesgoId) throws Exception {
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.3") + "/procedimientos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"procedimiento\":\"%s\",\"riesgoId\":%d,\"cuenta\":\"Inventarios\"}".formatted(texto, riesgoId)))
				.andExpect(status().isCreated());
	}

	private Escenario armar() throws Exception {
		// Desde el 2026-10-08 no hace falta ningún documento incorporado a la IA: sin base, sugiere igual.
		Usuario usuario = crearUsuario();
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

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Sugerencias Programa");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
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
