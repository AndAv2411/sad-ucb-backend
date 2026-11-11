package bo.edu.ucb.saducb.modules.mpa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.UUID;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class MpaControllerTest {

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
		usuario.setNombre("Usuario MPA");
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

	/** Crea proyecto + devuelve [token, faseId de la fase 5.2 "Elaboración del MPA"]. */
	private record Escenario(String token, Long faseId, Long proyectoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"SENIOR","miembros":[]}"""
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
		// orden 11 = codigo "5.2" (el MPA). Desde V36 la sigue la 5.3, Planificación detallada.
		return new Escenario(token, fases.get(10).getId(), proyectoId);
	}

	private Long faseId(Long proyectoId, String codigo) {
		return faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.filter(f -> f.getCodigo().equals(codigo))
				.findFirst()
				.orElseThrow()
				.getId();
	}

	private String extraerTexto(byte[] docx) throws Exception {
		try (XWPFDocument documento = new XWPFDocument(new ByteArrayInputStream(docx));
				XWPFWordExtractor extractor = new XWPFWordExtractor(documento)) {
			return extractor.getText();
		}
	}

	// El borrador compila en el .docx los datos ya cargados en fases anteriores (antecedentes, equipo,
	// materialidad, riesgos) — cada sección aparece con su valor real, no con el placeholder.
	@Test
	void generarBorradorCompilaDatosDeFasesAnteriores() throws Exception {
		Escenario e = armarEscenario();
		String nombreUnicoEquipo = "Auditora " + UUID.randomUUID();
		String descripcionUnicaRiesgo = "Riesgo de sobrevaloracion de inventario " + UUID.randomUUID();

		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "1.1") + "/entorno-externo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"sectorEconomico":"Comercio de ferreteria","marcoRegulatorio":"Ley 393 y circulares de ASFI",\
						"marcoNormativo":"NIIF para las PYMES; auditoria bajo NIA","factoresEconomicosActuales":"Inflacion",\
						"objetivosEstrategias":"Duplicar la red de sucursales",\
						"cumplimientoLeyes":"Declara impuestos a tiempo; un juicio laboral abierto","competidores":[]}"""));
		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "1.2") + "/naturaleza-entidad")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"actividadPrincipal":"Venta de herramientas","entornoTi":"ERP local sin interfaz contable",\
						"partesRelacionadas":"Compras a una empresa del socio mayoritario"}"""));

		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "2.1") + "/alcance-objetivo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"objetivoPrincipal":"Emitir opinion sobre razonabilidad","objetivosEspecificos":"1. Evaluar control interno\\n2. Revisar cuentas por cobrar",\
						"alcanceTrabajo":"Periodo 2026","enfoqueAuditoria":"Basado en riesgos, con pruebas sustantivas","equipo":[{"nombre":"%s","cargo":"Auditora Encargada","responsabilidad":"Supervisar","orden":1}]}"""
						.formatted(nombreUnicoEquipo)));

		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "4.1") + "/materialidad")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"empresaPie":false,"valorBase":100000.00,"porcentajeSeleccionado":0.05,"valorRedondeado":15000.00,\
						"justificacion":"Los ingresos son la cifra mas estable de la entidad","porcentajeInsignificante":0.05}"""));

		mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "4.3") + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"descripcion":"%s","manejoRiesgo":"MITIGAR","impacto":4,"probabilidad":3,\
						"estrategiaControl":"Revision periodica","comentarios":null,"referenciaNia":"NIA 315",\
						"riesgoControl":"MODERADO","riesgoDeteccion":"BAJO","justificacionNivel":"El inventario es la cuenta mas grande y no se cuenta hace dos anios"}"""
						.formatted(descripcionUnicaRiesgo)));

		// V72: un factor de fraude presente con su observación, otro descartado, y la conclusión.
		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "4.3") + "/fraude")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"respuestas":[{"codigo":"O7","respuesta":"SI","observacion":"Ventas al contado en sucursales"},						{"codigo":"A5","respuesta":"NO"}],"conclusion":"Riesgo de fraude bajo con un foco en el efectivo"}"""))
				.andExpect(status().isOk());

		String nombreUnicoCiclo = "Ventas " + UUID.randomUUID();
		String cicloCreado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"%s","descripcion":"Ciclo de ventas y cobranzas"}""".formatted(nombreUnicoCiclo)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long cicloId = ((Number) JsonPath.read(cicloCreado, "$.id")).longValue();

		String nombreUnicoFlujograma = "flujograma-ventas-" + UUID.randomUUID() + ".png";
		MockMultipartFile flujograma =
				new MockMultipartFile("archivo", nombreUnicoFlujograma, "image/png", "diagrama".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
				.file(flujograma)
				.param("faseId", faseId(e.proyectoId(), "3.2").toString())
				.param("contexto", "FLUJOGRAMA")
				.param("cicloId", cicloId.toString())
				.header("Authorization", "Bearer " + e.token()));

		String nombreUnicoMapaCalor = "mapa-calor-" + UUID.randomUUID() + ".png";
		MockMultipartFile mapaCalor =
				new MockMultipartFile("archivo", nombreUnicoMapaCalor, "image/png", "mapa de calor".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
				.file(mapaCalor)
				.param("faseId", faseId(e.proyectoId(), "4.3").toString())
				.param("contexto", "ANALISIS_RIESGO")
				.header("Authorization", "Bearer " + e.token()));

		byte[] docx = mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa/borrador").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
				.andReturn()
				.getResponse()
				.getContentAsByteArray();

		String texto = extraerTexto(docx);
		assertThat(texto).contains("Comercio de ferreteria");
		// V43 (2026-10-01): el enfoque va con el objetivo y el alcance; la justificación del nivel, bajo la matriz.
		assertThat(texto).contains("Enfoque de la auditoría").contains("Basado en riesgos, con pruebas sustantivas");
		assertThat(texto).contains("Justificación de la valoración")
				.contains("Por qué este nivel: El inventario es la cuenta mas grande y no se cuenta hace dos anios");
		assertThat(texto).contains("Duplicar la red de sucursales");
		// Un objetivo por renglón, con la numeración del sistema: la que se escribió a mano no se duplica.
		assertThat(texto).contains("Objetivos específicos:\n1. Evaluar control interno\n2. Revisar cuentas por cobrar");
		assertThat(texto).doesNotContain("1. 1.");
		// Los dos marcos se imprimen UNA sola vez, en el numeral 11 (la sección que el MPA tiene para
		// eso); el numeral 1 solo remite. Duplicarlos haría divergir las dos copias en cuanto alguien
		// edite el .docx en Word.
		assertThat(texto).contains("11. Normas y disposiciones legales aplicables");
		assertThat(texto).contains("ver el numeral 11");
		assertThat(texto.indexOf("Ley 393 y circulares de ASFI"))
				.isGreaterThan(texto.indexOf("11. Normas y disposiciones legales aplicables"));
		assertThat(texto).contains("NIIF para las PYMES; auditoria bajo NIA");
		assertThat(texto).contains(nombreUnicoEquipo);
		assertThat(texto).contains("Bs 15.000,00");
		// V72: solo los factores de fraude presentes, con su grupo y su observación, y la conclusión.
		assertThat(texto).contains("Factores de riesgo de fraude (NIA 240)").contains("Oportunidades")
				.contains("bienes de valor fáciles de sustraer. Observación: Ventas al contado en sucursales")
				.contains("Riesgo de fraude bajo con un foco en el efectivo")
				.doesNotContain("La relación entre la gerencia y el auditor actual o anterior es tensa.");
		// V71: la independencia de cada miembro; nadie la declaró todavía.
		assertThat(texto).contains("Independencia del equipo").contains("(pendiente)");
		// V69: los tres apartados nuevos de la fase 1.
		assertThat(texto).contains("Declara impuestos a tiempo; un juicio laboral abierto")
				.contains("ERP local sin interfaz contable")
				.contains("Compras a una empresa del socio mayoritario");
		// V68: el umbral (5 % de los 15.000 redondeados) y la justificación.
		assertThat(texto).contains("Umbral de errores claramente insignificantes (5 % de la materialidad global)")
				.contains("Bs 750,00");
		assertThat(texto).contains("Justificación del punto de referencia y del porcentaje")
				.contains("Los ingresos son la cifra mas estable de la entidad");
		assertThat(texto).contains(descripcionUnicaRiesgo);
		// El modelo de riesgo de auditoría también queda en el documento: 4x3 = 12 → inherente Moderado,
		// con control Moderado da incorrección material Moderada, y el auditor aceptó detección Baja.
		assertThat(texto).contains("RI / RC → RIM (RD)");
		assertThat(texto).contains("Moderado / Moderado → Moderado (RD Bajo)");
		assertThat(texto).contains("Anexo: Flujogramas de ciclos de negocio");
		assertThat(texto).contains(nombreUnicoFlujograma);
		assertThat(texto).contains(nombreUnicoCiclo);
		assertThat(texto).contains("Anexo: Mapa de calor de riesgos");
		assertThat(texto).contains(nombreUnicoMapaCalor);
		// El mapa se dibuja en el documento. Con el único riesgo sin ciclo, hay uno solo: el general.
		assertThat(texto).contains("Mapas de calor del riesgo inherente", "Todos los riesgos  (1 riesgo)");
		assertThat(texto).doesNotContain("Sin ciclo asignado  (");
	}

	// Pedido de auditoría (2026-09-30): un mapa de calor por ciclo, además del general. Los riesgos sin valorar no
	// cuentan en ninguno, y los que no tienen ciclo van a su propio mapa.
	@Test
	void elBorradorDibujaUnMapaDeCalorPorCiclo() throws Exception {
		Escenario e = armarEscenario();
		String bearer = "Bearer " + e.token();
		Long fase43 = faseId(e.proyectoId(), "4.3");
		java.util.Map<String, Long> ciclos = new java.util.HashMap<>();
		for (String nombre : List.of("Ventas", "Compras")) {
			String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
							.header("Authorization", bearer)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"nombre\":\"" + nombre + "\"}"))
					.andExpect(status().isCreated())
					.andReturn().getResponse().getContentAsString();
			ciclos.put(nombre, ((Number) JsonPath.read(creado, "$.id")).longValue());
		}
		for (String cuerpo : List.of(
				"{\"descripcion\":\"A\",\"cicloId\":" + ciclos.get("Ventas") + ",\"impacto\":5,\"probabilidad\":5}",
				"{\"descripcion\":\"B\",\"cicloId\":" + ciclos.get("Ventas") + ",\"impacto\":2,\"probabilidad\":1}",
				"{\"descripcion\":\"C\",\"cicloId\":" + ciclos.get("Compras") + ",\"impacto\":3,\"probabilidad\":3}",
				"{\"descripcion\":\"D\",\"impacto\":1,\"probabilidad\":1}",
				"{\"descripcion\":\"Sin valorar\",\"cicloId\":" + ciclos.get("Compras") + "}")) {
			mockMvc.perform(post("/api/v1/fases/" + fase43 + "/riesgos")
							.header("Authorization", bearer)
							.contentType(MediaType.APPLICATION_JSON)
							.content(cuerpo))
					.andExpect(status().isCreated());
		}

		byte[] docx = mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa/borrador").header("Authorization", bearer))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();

		String texto = extraerTexto(docx);
		assertThat(texto).contains(
				"Todos los riesgos  (4 riesgos)", "Ciclo: Compras  (1 riesgo)", "Ciclo: Ventas  (2 riesgos)",
				"Sin ciclo asignado  (1 riesgo)");
		assertThat(texto.indexOf("Todos los riesgos  (")).isLessThan(texto.indexOf("Ciclo: Compras  ("));
		assertThat(texto.indexOf("Ciclo: Compras  (")).isLessThan(texto.indexOf("Ciclo: Ventas  ("));
	}

	// Un proyecto recien creado, sin ninguna fase anterior llenada, igual genera un .docx valido —
	// las secciones sin datos quedan como placeholder en vez de romper la generacion.
	@Test
	void generarBorradorSinDatosPreviosNoFalla() throws Exception {
		Escenario e = armarEscenario();

		byte[] docx = mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa/borrador").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsByteArray();

		String texto = extraerTexto(docx);
		assertThat(texto).contains("pendiente");
		assertThat(texto).contains("[Completar]");
		// El numeral 11 imprime sus dos etiquetas aun sin datos: el auditor ve qué se espera ahí en vez
		// de una sección vacía, y el numeral 1 marca el hueco en vez de remitir a una sección sin nada.
		assertThat(texto).contains("Marco normativo");
		assertThat(texto).doesNotContain("ver el numeral 11");
		assertThat(texto).contains("No se subieron flujogramas todavía");
		assertThat(texto).contains("Todavía no hay riesgos valorados");
		// V72: sin evaluación de fraude guardada, la subsección no se imprime.
		assertThat(texto).doesNotContain("Factores de riesgo de fraude");
		// Sin imágenes subidas, el anexo para adjuntarlas no se imprime.
		assertThat(texto).doesNotContain("Anexo: Mapa de calor de riesgos");
	}

	// El programa (5.3 desde V36) entra como sección 7 (2026-09-29), agrupado por ciclo, y lo que vino de la IA —riesgos y
	// procedimientos— lleva la marca y, debajo de la tabla, por qué se aceptó. El encabezado lleva el logo de la U.C.B.
	@Test
	void elBorradorIncluyeElProgramaLasMarcasDeIaYElLogo() throws Exception {
		Escenario e = armarEscenario();
		String bearer = "Bearer " + e.token();
		String riesgo = mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "4.3") + "/riesgos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"descripcion":"Ventas registradas sin respaldo","impacto":4,"probabilidad":3,\
								"sugeridoPorIa":true,"justificacionAceptacion":"El cuestionario de ventas lo confirma."}"""))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(riesgo, "$.id")).longValue();
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ventas y cobranzas\"}"))
				.andReturn().getResponse().getContentAsString();
		Long cicloId = ((Number) JsonPath.read(ciclo, "$.id")).longValue();
		for (String cuerpo : List.of(
				"""
				{"procedimiento":"Confirmación externa de saldos","riesgoId":%d,"cicloId":%d,"aserciones":["EXISTENCIA","CORTE"],\
				"referenciaPapelTrabajo":"C-1","referenciaNia":"NIA 505","sugeridoPorIa":true,"sinRespaldoNormativo":true,\
				"justificacionAceptacion":"Es la prueba que pide la NIA 505 para la cartera."}""".formatted(riesgoId, cicloId),
				"{\"procedimiento\":\"Revisión analítica general\",\"cuenta\":\"Ingresos por ventas\"}")) {
			mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "5.3") + "/procedimientos")
							.header("Authorization", bearer)
							.contentType(MediaType.APPLICATION_JSON)
							.content(cuerpo))
					.andExpect(status().isCreated());
		}

		// Un asunto clave de la 5.1 (V53): va al final de la sección 6, con lo que falta como «(pendiente)».
		mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "5.1") + "/asuntos-clave")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"titulo\":\"Reconocimiento de ingresos\",\"practicaEmpresa\":\"Reconoce al facturar.\"}"))
				.andExpect(status().isCreated());
		// Y uno aceptado de la IA (V56): con su fuente, y en la lista de lo aceptado con su justificación.
		mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "5.1") + "/asuntos-clave")
						.header("Authorization", bearer)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"titulo":"Provisiones por juicios","fuente":"Asuntos Clave de Auditoria","sugeridoPorIa":true,\
								"justificacionAceptacion":"Hay tres juicios laborales abiertos."}"""))
				.andExpect(status().isCreated());

		byte[] docx = mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa/borrador").header("Authorization", bearer))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();

		String texto = extraerTexto(docx);
		assertThat(texto).contains("7. Planificación detallada: programa de auditoría");
		assertThat(texto.indexOf("6. Valoración del riesgo")).isLessThan(texto.indexOf("Asuntos clave de auditoría"));
		assertThat(texto.indexOf("Asuntos clave de auditoría")).isLessThan(texto.indexOf("7. Planificación detallada"));
		assertThat(texto).contains("1. Reconocimiento de ingresos", "Lo que hace la empresa: Reconoce al facturar.",
				"Lo que dice la norma: (pendiente)", "Lo que hace el auditor: (pendiente)");
		assertThat(texto).contains("2. Provisiones por juicios", "Fuente: Asuntos Clave de Auditoria",
				"Asuntos clave sugeridos por la IA y aceptados por el equipo", "Hay tres juicios laborales abiertos.");
		// Primero los ciclos, después las cuentas (V52).
		assertThat(texto.indexOf("Ciclo: Ventas y cobranzas")).isLessThan(texto.indexOf("Cuenta: Ingresos por ventas"));
		assertThat(texto).contains("Confirmación externa de saldos", "Existencia", "C-1", "NIA 505", "Revisión analítica general");
		assertThat(texto).contains(" IA  Ventas registradas sin respaldo", " IA  Confirmación externa de saldos");
		assertThat(texto).contains("Riesgos sugeridos por la IA y aceptados por el equipo");
		assertThat(texto).contains("Aceptado porque: El cuestionario de ventas lo confirma.");
		assertThat(texto).contains("Procedimientos sugeridos por la IA y aceptados por el equipo");
		// V54: lo aceptado sin respaldo normativo lo dice en el MPA.
		assertThat(texto).contains("Confirmación externa de saldos (sin respaldo normativo)");
		assertThat(texto).contains("Aceptado porque: Es la prueba que pide la NIA 505 para la cartera.");
		assertThat(texto).contains("12. Honorarios y facturación");

		try (XWPFDocument documento = new XWPFDocument(new ByteArrayInputStream(docx))) {
			assertThat(documento.getHeaderList()).hasSize(1);
			assertThat(documento.getHeaderList().getFirst().getAllPictures()).hasSize(1);
			assertThat(documento.getFooterList().getFirst().getText())
					.contains("Universidad Católica Boliviana «San Pablo»");
		}
	}

	// El estado del MPA antes de subir nada es 200 con bloqueado=false, no 404.
	@Test
	void estadoVacioAntesDeSubir() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.bloqueado").value(false))
				.andExpect(jsonPath("$.fechaBloqueo").doesNotExist());
	}

	private MockMultipartFile docx(String nombre) {
		return new MockMultipartFile("archivo", nombre,
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document", "contenido".getBytes());
	}

	private String revisor(Escenario e) throws Exception {
		Usuario revisor = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));
		return token(revisor.getEmail());
	}

	private Long idUltimaVersionFinal(Escenario e) throws Exception {
		String lista = mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias")
						.param("contexto", "MPA_FINAL")
						.param("faseId", e.faseId().toString())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(lista, "$[0].id")).longValue();
	}

	// Subir la versión final ya no bloquea (decisión del usuario, 2026-09-16): un documento equivocado se puede
	// borrar y reemplazar mientras la sub-fase no esté preparada.
	@Test
	void subirFinalNoBloqueaYSePuedeCorregir() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(docx("equivocado.docx"))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.bloqueado").value(false))
				.andExpect(jsonPath("$.fechaBloqueo").doesNotExist());

		mockMvc.perform(delete("/api/v1/evidencias/" + idUltimaVersionFinal(e)).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(docx("correcto.docx"))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.bloqueado").value(false));
	}

	// Preparar la sub-fase bloquea el MPA: ni subir (por /mpa/final ni por /evidencias) ni borrar la versión final.
	@Test
	void prepararBloqueaLaVersionFinal() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
				.file(docx("mpa-final.docx"))
				.header("Authorization", "Bearer " + e.token()));
		Long versionId = idUltimaVersionFinal(e);

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.bloqueado").value(true))
				.andExpect(jsonPath("$.fechaBloqueo").isNotEmpty());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(docx("otra.docx"))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("MPA bloqueado"));

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(docx("por-el-generico.docx"))
						.param("faseId", e.faseId().toString())
						.param("contexto", "MPA_FINAL")
						.header("Authorization", "Bearer " + e.token()))
				// Desde el 2026-10-01 la subida genérica no acepta un MPA final en ningún estado: entra por /mpa/final.
				.andExpect(status().isBadRequest());

		mockMvc.perform(delete("/api/v1/evidencias/" + versionId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("MPA bloqueado"));
	}

	// Una observación del revisor desbloquea el MPA: es justo cuando el equipo tiene que poder reemplazar el documento.
	@Test
	void observarDesbloqueaElMpa() throws Exception {
		Escenario e = armarEscenario();
		String tokenRevisor = revisor(e);
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
				.file(docx("mpa-final.docx"))
				.header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/observar")
						.header("Authorization", "Bearer " + tokenRevisor)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"comentario\":\"Subieron la versión sin firmar\"}"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.bloqueado").value(false));
		mockMvc.perform(delete("/api/v1/evidencias/" + idUltimaVersionFinal(e)).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(docx("mpa-firmado.docx"))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());
	}

	// Aprobada, el MPA sigue bloqueado (y el resto del contenido también, por validarNoAprobada).
	@Test
	void aprobadaSigueBloqueado() throws Exception {
		Escenario e = armarEscenario();
		String tokenRevisor = revisor(e);
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + tokenRevisor));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.bloqueado").value(true));
	}

	// Sobre otra sub-fase preparada, las evidencias que no son MPA_FINAL se siguen pudiendo subir como antes.
	@Test
	void elBloqueoNoAlcanzaAOtrasEvidencias() throws Exception {
		Escenario e = armarEscenario();
		Long fase51 = faseId(e.proyectoId(), "5.3");
		mockMvc.perform(post("/api/v1/fases/" + fase51 + "/preparar").header("Authorization", "Bearer " + e.token()));

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(docx("programa.docx"))
						.param("faseId", fase51.toString())
						.param("contexto", "PROGRAMA_AUDITORIA")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());
	}

	// Con la fase 5.2 ya APROBADO, subir el MPA final queda bloqueado por validarNoAprobada — 409.
	@Test
	void subirFinalSobreFaseAprobadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario revisor = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));
		String tokenRevisor = token(revisor.getEmail());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + tokenRevisor));

		MockMultipartFile archivo = new MockMultipartFile("archivo", "mpa-final.docx",
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document", "x".getBytes());
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict());
	}

	// Un usuario ajeno al proyecto no puede ver el estado del MPA — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	/**
	 * La advertencia de fases anteriores sin empezar (pedido del usuario, 2026-09-22). Un proyecto recién creado
	 * tiene las 11 sub-fases en "Por iniciar", así que las 10 anteriores al MPA entran al aviso. Con más de tres, el
	 * mensaje cuenta en vez de enumerarlas todas, pero la lista completa igual viaja en `fases`.
	 */
	@Test
	void elEstadoAvisaDeLasFasesAnterioresSinEmpezar() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.advertencia.fases.length()").value(10))
				.andExpect(jsonPath("$.advertencia.fases[0].codigo").value("1.1"))
				.andExpect(jsonPath("$.advertencia.fases[9].codigo").value("5.1"))
				.andExpect(jsonPath("$.advertencia.mensaje").value(containsString("10 sub-fases")))
				.andExpect(jsonPath("$.advertencia.mensaje").value(containsString("Por iniciar")))
				.andExpect(jsonPath("$.advertencia.mensaje").value(containsString("antes de subir la versión final")));
	}

	/**
	 * Es una advertencia, no un bloqueo: con las 10 anteriores sin empezar, la versión final se sube igual (201 del
	 * servicio de evidencias adentro, 200 acá) y el aviso vuelve en la respuesta, para quien entró directo a subir
	 * sin mirar la pantalla.
	 */
	@Test
	void laAdvertenciaNoImpideSubirLaVersionFinal() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(docx("mpa-final.docx"))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.bloqueado").value(false))
				.andExpect(jsonPath("$.advertencia.fases.length()").value(10));
	}

	/**
	 * Una sub-fase deja de contar en cuanto sale de "Por iniciar", sin esperar a que la aprueben: preparada ya es
	 * trabajo hecho y entregado a revisión. Observada también sale del aviso — alguien la trabajó y el revisor la
	 * devolvió, que es un problema distinto del que esta advertencia señala.
	 */
	@Test
	void unaFasePreparadaYaNoEntraEnLaAdvertencia() throws Exception {
		Escenario e = armarEscenario();
		Long fase11 = faseId(e.proyectoId(), "1.1");

		mockMvc.perform(post("/api/v1/fases/" + fase11 + "/preparar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.advertencia.fases.length()").value(9))
				.andExpect(jsonPath("$.advertencia.fases[0].codigo").value("1.2"));
	}

	/**
	 * Sin nada pendiente no hay advertencia: viene `null`, no una lista vacía. Así la pantalla pregunta una sola
	 * cosa —¿vino algo?— en vez de mirar si el arreglo tiene elementos.
	 */
	@Test
	void sinFasesPendientesNoHayAdvertencia() throws Exception {
		Escenario e = armarEscenario();
		for (Fase fase : faseRepository.findByProyectoIdOrderByOrden(e.proyectoId())) {
			if (fase.getOrden() < 11) {
				mockMvc.perform(post("/api/v1/fases/" + fase.getId() + "/preparar")
								.header("Authorization", "Bearer " + e.token()))
						.andExpect(status().isOk());
			}
		}

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.advertencia").doesNotExist());
	}

	/** Con una sola pendiente el mensaje la nombra y va en singular, no "1 sub-fases". */
	@Test
	void conUnaSolaPendienteElMensajeLaNombra() throws Exception {
		Escenario e = armarEscenario();
		for (Fase fase : faseRepository.findByProyectoIdOrderByOrden(e.proyectoId())) {
			if (fase.getOrden() < 11 && !"3.2".equals(fase.getCodigo())) {
				mockMvc.perform(post("/api/v1/fases/" + fase.getId() + "/preparar")
						.header("Authorization", "Bearer " + e.token()));
			}
		}

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.advertencia.fases.length()").value(1))
				.andExpect(jsonPath("$.advertencia.mensaje").value(containsString("La sub-fase 3.2 Flujogramas")))
				.andExpect(jsonPath("$.advertencia.mensaje").value(containsString("conviene revisarla")));
	}

}
