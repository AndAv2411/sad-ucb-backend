package bo.edu.ucb.saducb.modules.riesgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sugerencias de riesgos con IA (4.3) contra un servicio de IA falso: se ejercita el cliente HTTP real, el
 * enmascarado de verdad y el registro en rag_consulta_log. Lo que se fija, sobre todo, son las dos promesas del
 * caso de uso: <b>ningún nombre real sale hacia la IA</b>, y <b>la IA no guarda nada</b> sin que el estudiante lo
 * acepte.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SugerenciaRiesgoIaTest {

	private static final String PASSWORD = "clave12345";
	private static final String RAZON_SOCIAL = "Embotelladora Andina S.A.";
	private static final String NOMBRE_MIEMBRO = "Rosario Quispe Mamani";

	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();

	/** Lo que devolvería el servicio real: la sugerencia trae el marcador, no el nombre. */
	private static final String RESPUESTA_IA = """
			{"sugerencias": [{"descripcion": "Ventas de ENTIDAD_01 registradas sin respaldo",
			  "categoria": "Ingresos", "impacto": 4, "probabilidad": 3, "referencia_nia": "NIA 240",
			  "justificacion": "PERSONA_01 declaró que no se concilian las ventas.",
			  "justificacion_nivel": "Las ventas de ENTIDAD_01 son la cuenta más grande."}],
			 "fragmentos": [{"documento_id": 1, "referencia": "NIA 240", "distancia": 0.2},
			                {"documento_id": 1, "referencia": "NIA 240", "distancia": 0.3},
			                {"documento_id": 2, "referencia": "NIA 315", "distancia": 0.4}],
			 "contexto_recortado": false, "modelo": "ollama/llama3.1:8b",
			 "prompt_usado": "PERFIL: ENTIDAD_01 embotella bebidas", "respuesta_modelo": {"sugerencias": []}}""";

	@DynamicPropertySource
	static void apuntarAlServicioFalso(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.ia.url", IA::url);
		registro.add("sad-ucb.ia.timeout-respuesta", () -> "5s");
	}

	@AfterAll
	static void detenerServicioFalso() {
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

	private record Escenario(String token, Long proyectoId, Map<String, Long> faseIdPorCodigo) {

		Long fase(String codigo) {
			return faseIdPorCodigo.get(codigo);
		}
	}

	@BeforeEach
	void preparar() {
		IA.reiniciar();
		IA.responder("/ia/extraer-texto", 200, "{\"texto\": \"¿Se concilian las ventas de Embotelladora Andina? No.\"}");
		IA.responder("/ia/sugerir-riesgos", 200, RESPUESTA_IA);
	}

	// El corazón del caso de uso: la razón social (entera y sin "S.A."), y el nombre de un miembro, no llegan al
	// servicio de IA; la respuesta vuelve con los nombres reales y nada se guarda en la matriz.
	@Test
	void enmascaraElContextoRestituyeLosNombresYNoGuardaNada() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.fase("1.2") + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"actividadPrincipal":"Embotelladora Andina produce gaseosas; contadora: Rosario Quispe Mamani"}"""))
				.andExpect(status().isOk());
		subirCuestionario(e, "cuestionario-ventas.pdf", "application/pdf");

		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos/sugerencias-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias[0].descripcion")
						.value("Ventas de " + RAZON_SOCIAL + " registradas sin respaldo"))
				.andExpect(jsonPath("$.sugerencias[0].justificacion")
						.value(NOMBRE_MIEMBRO + " declaró que no se concilian las ventas."))
				.andExpect(jsonPath("$.sugerencias[0].justificacionNivel")
						.value("Las ventas de " + RAZON_SOCIAL + " son la cuenta más grande."))
				.andExpect(jsonPath("$.sugerencias[0].impacto").value(4))
				.andExpect(jsonPath("$.sugerencias[0].referenciaNia").value("NIA 240"))
				.andExpect(jsonPath("$.cuestionariosLeidos[0]").value("cuestionario-ventas.pdf"))
				.andExpect(jsonPath("$.normasConsultadas.length()").value(2))
				.andExpect(jsonPath("$.modelo").value("ollama/llama3.1:8b"));

		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContainIgnoringCase("Andina").doesNotContain("Quispe");
		assertThat(enviado).contains("ENTIDAD_01 produce gaseosas", "contadora: PERSONA_01",
				"¿Se concilian las ventas de ENTIDAD_01? No.");
		// El nombre del archivo tampoco sale: el cuestionario se identifica por su ciclo.
		assertThat(enviado).contains("\"nombre\":\"Ventas\"").doesNotContain("cuestionario-ventas");

		mockMvc.perform(get("/api/v1/fases/" + e.fase("4.3") + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Lo que el equipo ya escribió en otras sub-fases también llega a la IA (2026-09-29): la materialidad con sus
	// cuentas, el alcance de 2.1, los hallazgos y las observaciones vigentes del revisor. Enmascarado, y la pantalla
	// recibe en palabras qué se consultó.
	@Test
	void tambienLeeMaterialidadAlcanceHallazgosYObservaciones() throws Exception {
		Escenario e = armarEscenario();
		String bearer = "Bearer " + e.token();
		mockMvc.perform(put("/api/v1/fases/" + e.fase("4.1") + "/materialidad")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"empresaPie":false,"puntoReferencia":"Ingresos","valorBase":98296291.08,\
								"rangoPieMin":0.50,"rangoPieMax":3.00,"porcentajeSeleccionado":0.02,\
								"rangoDesempenoMin":70.00,"rangoDesempenoMax":80.00,"porcentajeDesempeno":0.75,\
								"baseMaterialidadEspecifica":98296291.08,"materialidadesEspecificas":[\
								{"cuenta":"Cuentas por cobrar de Embotelladora Andina","saldo":5278840.62,"orden":0},\
								{"cuenta":"Maquinaria","saldo":18506163.26,"orden":1}]}"""))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/fases/" + e.fase("2.1") + "/alcance-objetivo")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"objetivoPrincipal":"Opinar sobre los estados financieros de Embotelladora Andina",\
								"alcanceTrabajo":"Ciclo de ventas y cuentas por cobrar","equipo":[]}"""))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"condicion":"Facturas emitidas sin firma del cliente","causa":"No hay control de despacho",\
								"efecto":"Ingresos posiblemente sobrevaluados"}"""))
				.andExpect(status().isCreated());
		// Uno rechazado (V64) no es un hallazgo: ni se cuenta ni llega.
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"condicion\":\"Propuesta descartada por el gerente\"}"))
				.andExpect(status().isCreated());
		jdbcTemplate.update("UPDATE hallazgo SET estado = 'RECHAZADO', motivo_rechazo = 'No aplica' WHERE condicion = ?",
				"Propuesta descartada por el gerente");
		// Una observación vigente (1.2 observada) y una resuelta (1.1 aprobada), que no tiene que llegar.
		jdbcTemplate.update("UPDATE fase SET estado = 'OBSERVADO', comentario_observacion = ? WHERE id = ?",
				"Considerar el inventario en consignación", e.fase("1.2"));
		jdbcTemplate.update("UPDATE fase SET estado = 'APROBADO', comentario_observacion = ? WHERE id = ?",
				"Esto ya se corrigió", e.fase("1.1"));

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fuentesConsultadas.length()").value(4))
				.andExpect(jsonPath("$.fuentesConsultadas[0]").value("Materialidad de 4.1, con 2 cuentas"))
				.andExpect(jsonPath("$.fuentesConsultadas[2]").value("1 hallazgo del proyecto"))
				.andExpect(jsonPath("$.fuentesConsultadas[3]").value("1 observación del revisor"));

		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContainIgnoringCase("Andina").doesNotContain("Esto ya se corrigió")
				.doesNotContain("Propuesta descartada");
		assertThat((String) JsonPath.read(enviado, "$.contexto.materialidad.cuentas[0].cuenta"))
				.isEqualTo("Cuentas por cobrar de ENTIDAD_01");
		assertThat((Number) JsonPath.read(enviado, "$.contexto.materialidad.global")).isNotNull();
		assertThat((String) JsonPath.read(enviado, "$.contexto.materialidad.moneda")).isEqualTo("BOB");
		assertThat((String) JsonPath.read(enviado, "$.contexto.alcance.objetivo_principal"))
				.isEqualTo("Opinar sobre los estados financieros de ENTIDAD_01");
		assertThat((String) JsonPath.read(enviado, "$.contexto.hallazgos[0]"))
				.isEqualTo("Condición: Facturas emitidas sin firma del cliente; causa: No hay control de despacho; "
						+ "efecto: Ingresos posiblemente sobrevaluados");
		assertThat((String) JsonPath.read(enviado, "$.contexto.observaciones[0].subfase")).startsWith("1.2 ");
	}

	// 2026-11-11: también llegan los apartados nuevos del perfil (NIA 250, TI y partes relacionadas, V69), los factores
	// de fraude presentes con la conclusión (V72), el entendimiento de los ciclos (V70) y el impacto y la debilidad de
	// control de los hallazgos (V67). Todo enmascarado, y cada fuente nombrada en la pantalla.
	@Test
	void tambienLeeFraudeEntendimientoDeCiclosYLosApartadosNuevosDelPerfil() throws Exception {
		Escenario e = armarEscenario();
		String bearer = "Bearer " + e.token();
		mockMvc.perform(put("/api/v1/fases/" + e.fase("1.1") + "/entorno-externo")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cumplimientoLeyes\":\"Embotelladora Andina tiene un juicio laboral abierto\",\"competidores\":[]}"))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/fases/" + e.fase("1.2") + "/naturaleza-entidad")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"entornoTi":"ERP local sin interfaz contable",\
								"partesRelacionadas":"Compras a una empresa de Rosario Quispe Mamani"}"""))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/fases/" + e.fase("4.3") + "/fraude")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"respuestas":[{"codigo":"O7","respuesta":"SI","observacion":"Embotelladora Andina cobra en efectivo"},\
								{"codigo":"A5","respuesta":"NO"}],"conclusion":"Riesgo de fraude bajo, con foco en el efectivo"}"""))
				.andExpect(status().isOk());
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ventas\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(ciclo, "$.id")).longValue();
		mockMvc.perform(put("/api/v1/fases/" + e.fase("3.2") + "/flujogramas/" + cicloId + "/entendimiento")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"narrativaProceso":"El vendedor de Embotelladora Andina factura y caja cobra",\
								"pruebaRecorrido":"Factura 1520 sin firma de recepción"}"""))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"condicion":"Despachos sin orden firmada","impacto":"ALTO","debilidadControlInterno":true}"""))
				.andExpect(status().isCreated());

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fuentesConsultadas[?(@ == '1 factor de riesgo de fraude de 4.3')]").exists())
				.andExpect(jsonPath("$.fuentesConsultadas[?(@ == 'Entendimiento de 1 ciclo de 3.2')]").exists());

		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat(enviado).doesNotContainIgnoringCase("Andina").doesNotContain("Quispe");
		assertThat((String) JsonPath.read(enviado, "$.perfil_entidad.cumplimiento_leyes"))
				.isEqualTo("ENTIDAD_01 tiene un juicio laboral abierto");
		assertThat((String) JsonPath.read(enviado, "$.perfil_entidad.entorno_ti")).isEqualTo("ERP local sin interfaz contable");
		assertThat((String) JsonPath.read(enviado, "$.perfil_entidad.partes_relacionadas"))
				.isEqualTo("Compras a una empresa de PERSONA_01");
		assertThat((String) JsonPath.read(enviado, "$.contexto.fraude.presentes[0].grupo")).isEqualTo("Oportunidades");
		assertThat((String) JsonPath.read(enviado, "$.contexto.fraude.presentes[0].factor"))
				.isEqualTo("La entidad maneja montos importantes de efectivo o bienes de valor fáciles de sustraer.");
		assertThat((String) JsonPath.read(enviado, "$.contexto.fraude.presentes[0].observacion"))
				.isEqualTo("ENTIDAD_01 cobra en efectivo");
		assertThat((List<?>) JsonPath.read(enviado, "$.contexto.fraude.presentes")).hasSize(1);
		assertThat((String) JsonPath.read(enviado, "$.contexto.fraude.conclusion"))
				.isEqualTo("Riesgo de fraude bajo, con foco en el efectivo");
		assertThat((String) JsonPath.read(enviado, "$.contexto.entendimiento_ciclos[0].ciclo")).isEqualTo("Ventas");
		assertThat((String) JsonPath.read(enviado, "$.contexto.entendimiento_ciclos[0].narrativa_proceso"))
				.isEqualTo("El vendedor de ENTIDAD_01 factura y caja cobra");
		assertThat((String) JsonPath.read(enviado, "$.contexto.hallazgos[0]"))
				.isEqualTo("Condición: Despachos sin orden firmada; impacto alto; revela una debilidad de control interno");
	}

	// V60: los documentos limitados a otros usos de la IA (la guía de asuntos clave, por ejemplo) no se consultan.
	@Test
	void noConsultaLosDocumentosLimitadosAOtrosUsos() throws Exception {
		Long soloAsuntos = documentoLimitadoA("[\"ASUNTOS_CLAVE\"]");
		Long tambienRiesgos = documentoLimitadoA("[\"RIESGOS\", \"ASUNTOS_CLAVE\"]");
		try {
			sugerir(armarEscenario()).andExpect(status().isOk());
			List<Number> excluidos = JsonPath.read(
					IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto(), "$.excluir_documentos");
			assertThat(excluidos.stream().map(Number::longValue).toList()).contains(soloAsuntos).doesNotContain(tambienRiesgos);
		} finally {
			jdbcTemplate.update("DELETE FROM diccionario_documento WHERE id IN (?, ?)", soloAsuntos, tambienRiesgos);
		}
	}

	/** Un documento de la base limitado a esos usos de la IA (V60), como lo deja el administrador. */
	private Long documentoLimitadoA(String usosJson) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO diccionario_documento (categoria, nombre, url_storage, subido_por, usos_ia)
				VALUES ('DOCUMENTO', ?, 'prueba://usos', (SELECT min(id) FROM usuario), ?::jsonb) RETURNING id""", Long.class, "Limitado " + usosJson, usosJson);
	}

	// Un proyecto recién empezado no tiene nada de eso: el contexto va vacío y la consulta funciona igual.
	@Test
	void sinNadaMasEscritoElContextoVaVacio() throws Exception {
		Escenario e = armarEscenario();
		sugerir(e).andExpect(status().isOk()).andExpect(jsonPath("$.fuentesConsultadas.length()").value(0));
		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat((Map<?, ?>) JsonPath.read(enviado, "$.contexto")).isEmpty();
	}

	// Una consulta a la vez por sub-fase (2026-09-29): la segunda, mientras la primera sigue, recibe 409 en vez de
	// quedar en cola detrás de ella en el modelo. Al terminar la primera, la sub-fase se libera.
	@Test
	void unaSegundaConsultaMientrasLaPrimeraSigueDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		IA.demorar(java.time.Duration.ofMillis(1500));
		var hilo = java.util.concurrent.Executors.newSingleThreadExecutor();
		try {
			var primera = hilo.submit(() -> sugerir(e).andReturn().getResponse().getStatus());
			// Recién cuando la primera llegó al servicio de IA la sub-fase está tomada.
			for (int i = 0; i < 50 && IA.peticiones("/ia/sugerir-riesgos").isEmpty(); i++) {
				Thread.sleep(50);
			}
			sugerir(e)
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("Consulta en curso"));
			assertThat(primera.get(10, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(200);
		} finally {
			hilo.shutdownNow();
		}
		IA.demorar(java.time.Duration.ZERO);
		sugerir(e).andExpect(status().isOk());
		assertThat(IA.peticiones("/ia/sugerir-riesgos")).hasSize(2);
	}

	// Una consulta que falla también libera la sub-fase: si no, un corte de la IA la dejaría bloqueada hasta
	// reiniciar el backend.
	@Test
	void unaConsultaQueFallaLiberaLaSubFase() throws Exception {
		Escenario e = armarEscenario();
		IA.responder("/ia/sugerir-riesgos", 500, "{}");
		sugerir(e).andExpect(status().isServiceUnavailable());
		IA.responder("/ia/sugerir-riesgos", 200, RESPUESTA_IA);
		sugerir(e).andExpect(status().isOk());
	}

	// Cada consulta queda registrada para la auditoría académica, enmascarada como salió.
	@Test
	void laConsultaQuedaEnElRegistroEnmascarada() throws Exception {
		Escenario e = armarEscenario();
		sugerir(e).andExpect(status().isOk());

		List<RagConsultaLog> registro = ragConsultaLogRepository.findByProyectoIdOrderByIdDesc(e.proyectoId());
		assertThat(registro).hasSize(1);
		assertThat(registro.getFirst().getTipoConsulta()).isEqualTo("SUGERENCIA_RIESGO");
		assertThat(registro.getFirst().getPrompt()).isEqualTo("PERFIL: ENTIDAD_01 embotella bebidas");
		assertThat(registro.getFirst().getUsuarioId()).isNotNull();
	}

	// Un archivo que la IA no puede leer no corta la consulta: queda en omitidos con el motivo que dio el servicio.
	// Una imagen ni se manda: se sabe de antemano que no tiene texto.
	@Test
	void unCuestionarioIlegibleQuedaOmitidoConSuMotivo() throws Exception {
		Escenario e = armarEscenario();
		subirCuestionario(e, "escaneo.pdf", "application/pdf");
		subirCuestionario(e, "foto.png", "image/png");
		IA.responder("/ia/extraer-texto", 422, "{\"detail\": \"El documento no tiene texto extraíble.\"}");

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cuestionariosLeidos.length()").value(0))
				.andExpect(jsonPath("$.cuestionariosOmitidos.length()").value(2))
				.andExpect(jsonPath("$.cuestionariosOmitidos[?(@.nombreArchivo=='escaneo.pdf')].motivo")
						.value("El documento no tiene texto extraíble."))
				.andExpect(jsonPath("$.cuestionariosOmitidos[?(@.nombreArchivo=='foto.png')].motivo")
						.value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.startsWith("Es una imagen"))));
		assertThat(IA.peticiones("/ia/extraer-texto")).hasSize(1);
	}

	// Sin base de conocimientos la IA responde igual (2026-10-08): sugiere con lo del proyecto, sin citar, y lo dice.
	// El backend ya no exige ningún documento incorporado (el escenario no crea ninguno).
	@Test
	void sinBaseDeConocimientosSugiereIgualYDiceElRespaldo() throws Exception {
		Escenario e = armarEscenario();
		IA.responder("/ia/sugerir-riesgos", 200, """
				{"sugerencias": [{"descripcion": "Ventas de ENTIDAD_01 sin respaldo", "categoria": "Ingresos",
				  "impacto": 4, "probabilidad": 3, "referencia_nia": null, "justificacion": null,
				  "justificacion_nivel": null}],
				 "fragmentos": [], "contexto_recortado": false, "respaldo": "BASE_VACIA", "modelo": "m",
				 "prompt_usado": "p", "respuesta_modelo": {}}""");
		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.respaldo").value("BASE_VACIA"))
				.andExpect(jsonPath("$.normasConsultadas.length()").value(0))
				.andExpect(jsonPath("$.sugerencias[0].referenciaNia").value(org.hamcrest.Matchers.nullValue()));
	}

	// Un servicio de IA anterior al 2026-10-08 no manda `respaldo`: si citó normas, las tuvo.
	@Test
	void conUnServicioAnteriorElRespaldoSeDeduceDeLasNormas() throws Exception {
		Escenario e = armarEscenario();
		sugerir(e).andExpect(status().isOk()).andExpect(jsonPath("$.respaldo").value("NORMATIVO"));
	}

	// El 409 del servicio de IA sigue traduciéndose, por si un servicio anterior a esta versión lo manda.
	@Test
	void unServicioAnteriorSinNormasSigueDando409() throws Exception {
		Escenario e = armarEscenario();
		IA.responder("/ia/sugerir-riesgos", 409, "{\"detail\": \"vacía\"}");
		sugerir(e).andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Base de conocimientos vacía"));
	}

	// Una consulta a la vez en todo el sistema (2026-10-08): el modelo local atiende de a una. La de otra sub-fase
	// recibe enseguida 409 «IA ocupada», sin llegar al servicio; al terminar la primera, entra.
	@Test
	void conLaIaOcupadaPorOtraSubFaseDevuelve409IaOcupada() throws Exception {
		Escenario a = armarEscenario();
		Escenario b = armarEscenario();
		IA.demorar(java.time.Duration.ofMillis(1500));
		var hilo = java.util.concurrent.Executors.newSingleThreadExecutor();
		try {
			var primera = hilo.submit(() -> sugerir(a).andReturn().getResponse().getStatus());
			for (int i = 0; i < 50 && IA.peticiones("/ia/sugerir-riesgos").isEmpty(); i++) {
				Thread.sleep(50);
			}
			sugerir(b)
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.title").value("IA ocupada"));
			assertThat(primera.get(10, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(200);
		} finally {
			hilo.shutdownNow();
		}
		assertThat(IA.peticiones("/ia/sugerir-riesgos")).hasSize(1);
		IA.demorar(java.time.Duration.ZERO);
		sugerir(b).andExpect(status().isOk());
	}

	// Degradación elegante: la IA caída es un 503 legible, y el resto de la matriz sigue funcionando.
	@Test
	void servicioCaidoDevuelve503() throws Exception {
		Escenario e = armarEscenario();
		IA.responder("/ia/sugerir-riesgos", 500, "{\"detail\": \"boom\"}");
		sugerir(e).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("Servicio de IA no disponible"));
		assertThat(ragConsultaLogRepository.findByProyectoIdOrderByIdDesc(e.proyectoId())).isEmpty();
	}

	@Test
	void soloExisteEnLaSubFase43() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.1") + "/riesgos/sugerencias-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
		assertThat(IA.peticiones()).isEmpty();
	}

	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		String ajeno = token(crearUsuario("Otra Persona").getEmail());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos/sugerencias-ia")
						.header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
		assertThat(IA.peticiones()).isEmpty();
	}

	// ------------------------------------------------------------------------------------------------------------

	// V35: la IA recibe los ciclos del proyecto y la sugerencia vuelve colgada del que nombró. "Ingresos" es el de
	// RESPUESTA_IA; uno que no existe en el proyecto queda sin ciclo en vez de crear uno nuevo.
	@Test
	void laSugerenciaVuelveConElCicloDelProyectoQueNombroLaIa() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"ingresos\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias[0].cicloId").value(cicloId))
				.andExpect(jsonPath("$.sugerencias[0].cicloNombre").value("ingresos"));
		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat((List<String>) JsonPath.read(enviado, "$.ciclos")).containsExactly("ingresos");
	}

	@Test
	void sinUnCicloConEseNombreLaSugerenciaQuedaSinCiclo() throws Exception {
		Escenario e = armarEscenario();
		sugerir(e)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugerencias[0].cicloId").value(org.hamcrest.Matchers.nullValue()));
	}

	private org.springframework.test.web.servlet.ResultActions sugerir(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos/sugerencias-ia")
				.header("Authorization", "Bearer " + e.token()));
	}

	/**
	 * Las preguntas aprobadas de la 3.1 (V48) llegan a la IA como un cuestionario por ciclo, enmascaradas; las pendientes
	 * y las rechazadas no, porque todavía no pasaron por un revisor.
	 */
	@Test
	void soloLasPreguntasAprobadasLleganALaIa() throws Exception {
		Escenario e = armarEscenario();
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ventas\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(ciclo, "$.id")).longValue();
		Map<String, Long> ids = new java.util.LinkedHashMap<>();
		for (String texto : List.of(
				"¿Embotelladora Andina concilia las ventas cada mes?", "¿Hay segregación en caja?", "¿Se aprueban los descuentos?")) {
			String creada = mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
							.header("Authorization", "Bearer " + e.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"cicloId\":%d,\"texto\":\"%s\"}".formatted(cicloId, texto)))
					.andExpect(status().isCreated())
					.andReturn().getResponse().getContentAsString();
			ids.put(texto, ((Number) JsonPath.read(creada, "$.id")).longValue());
		}
		// El creador es SENIOR y no revisa: los estados se ponen directo, que acá lo que se prueba es lo que viaja.
		jdbcTemplate.update("UPDATE cuestionario_pregunta SET estado = 'APROBADA' WHERE id = ?",
				ids.get("¿Embotelladora Andina concilia las ventas cada mes?"));
		jdbcTemplate.update("UPDATE cuestionario_pregunta SET estado = 'RECHAZADA', motivo_rechazo = 'Ambigua' WHERE id = ?",
				ids.get("¿Se aprueban los descuentos?"));
		// Una aprobada sin ciclo (V58) va aparte, con su nombre: no «de null».
		String sinCiclo = mockMvc.perform(post("/api/v1/fases/" + e.fase("3.1") + "/preguntas-cuestionario")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"texto\":\"¿Se archivan las actas del directorio?\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		jdbcTemplate.update("UPDATE cuestionario_pregunta SET estado = 'APROBADA' WHERE id = ?",
				((Number) JsonPath.read(sinCiclo, "$.id")).longValue());

		mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos/sugerencias-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cuestionariosLeidos[0]").value("Preguntas aprobadas de Ventas (1)"))
				.andExpect(jsonPath("$.cuestionariosLeidos[1]").value("Preguntas aprobadas sin ciclo (1)"));

		String enviado = IA.peticiones("/ia/sugerir-riesgos").getFirst().cuerpoComoTexto();
		assertThat(enviado)
				.contains("Preguntas aprobadas de Ventas", "1. ¿ENTIDAD_01 concilia las ventas cada mes?")
				.contains("Preguntas aprobadas sin ciclo", "¿Se archivan las actas del directorio?")
				.doesNotContain("de null")
				.doesNotContain("Andina")
				.doesNotContain("segregación")
				.doesNotContain("descuentos");
	}

	/** Cada cuestionario en su propio ciclo: el primero se llama "Ventas", los demás llevan el nombre del archivo. */
	private void subirCuestionario(Escenario e, String nombre, String mime) throws Exception {
		String nombreCiclo = nombre.startsWith("cuestionario-ventas") ? "Ventas" : "Ciclo " + nombre;
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"" + nombreCiclo + "\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(ciclo, "$.id")).longValue();
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(new MockMultipartFile("archivo", nombre, mime, "contenido".getBytes(StandardCharsets.UTF_8)))
						.param("faseId", e.fase("3.1").toString())
						.param("contexto", "CUESTIONARIO_CI")
						.param("cicloId", cicloId.toString())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = crearUsuario(NOMBRE_MIEMBRO);
		String token = token(usuario.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"%s","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID(), RAZON_SOCIAL);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(token, proyectoId, fases);
	}

	private Usuario crearUsuario(String nombre) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre);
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
