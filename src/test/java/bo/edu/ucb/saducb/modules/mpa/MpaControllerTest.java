package bo.edu.ucb.saducb.modules.mpa;

import static org.assertj.core.api.Assertions.assertThat;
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
		// orden 11 = codigo "5.2" (Elaboración del MPA), última de las 11 sub-fases.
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
						{"sectorEconomico":"Comercio de ferreteria","marcoRegulatorioEspecifico":"NIA","factoresEconomicosActuales":"Inflacion","competidores":[]}"""));

		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "2.1") + "/alcance-objetivo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"objetivoPrincipal":"Emitir opinion sobre razonabilidad","objetivosEspecificos":"Evaluar control interno",\
						"alcanceTrabajo":"Periodo 2026","equipo":[{"nombre":"%s","cargo":"Auditora Encargada","responsabilidad":"Supervisar","orden":1}]}"""
						.formatted(nombreUnicoEquipo)));

		mockMvc.perform(put("/api/v1/fases/" + faseId(e.proyectoId(), "4.1") + "/materialidad")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"empresaPie":false,"valorBase":100000.00,"porcentajeSeleccionado":0.05,"valorRedondeado":15000.00}"""));

		mockMvc.perform(post("/api/v1/fases/" + faseId(e.proyectoId(), "4.3") + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"descripcion":"%s","categoria":"Financiero","manejoRiesgo":"MITIGAR","impacto":4,"probabilidad":3,\
						"estrategiaControl":"Revision periodica","comentarios":null,"referenciaNia":"NIA 315"}"""
						.formatted(descripcionUnicaRiesgo)));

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
		assertThat(texto).contains(nombreUnicoEquipo);
		assertThat(texto).contains("15000.00");
		assertThat(texto).contains(descripcionUnicaRiesgo);
		assertThat(texto).contains("Anexo: Flujogramas de ciclos de negocio");
		assertThat(texto).contains(nombreUnicoFlujograma);
		assertThat(texto).contains(nombreUnicoCiclo);
		assertThat(texto).contains("Anexo: Mapa de calor de riesgos");
		assertThat(texto).contains(nombreUnicoMapaCalor);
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
		assertThat(texto).contains("No se subieron flujogramas todavía");
		assertThat(texto).contains("No se subió una imagen del mapa de calor todavía");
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

	// Subir la version final marca bloqueado=true automaticamente (decision confirmada con el usuario).
	@Test
	void subirFinalMarcaBloqueado() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "mpa-final.docx",
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document", "contenido".getBytes());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/mpa/final")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.bloqueado").value(true))
				.andExpect(jsonPath("$.fechaBloqueo").isNotEmpty());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/mpa").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.bloqueado").value(true));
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
}
