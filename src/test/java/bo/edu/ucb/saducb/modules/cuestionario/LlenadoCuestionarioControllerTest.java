package bo.edu.ucb.saducb.modules.cuestionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * El llenado del cuestionario de la 3.1 (V62, pedido P7 de la presentación del 2026-10-13): solo se responden las
 * aprobadas, editar el texto borra la respuesta, las observaciones son una por grupo y llevan versión, borrar una
 * sección borra la suya, todo se bloquea con la 3.1 revisada, y el Word sale con la numeración de la pantalla.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class LlenadoCuestionarioControllerTest {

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
	private JdbcTemplate jdbcTemplate;

	/** Ana creó el proyecto (SENIOR) y escribe; Bruno es GERENTE y revisa; ventas es un ciclo. */
	private record Escenario(Long fase31, String ana, String bruno, Long ventas) {
	}

	private Usuario crearUsuario(String nombre, RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(Usuario usuario) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private ResultActions como(String token, MockHttpServletRequestBuilder pedido, String cuerpo) throws Exception {
		pedido.header("Authorization", "Bearer " + token);
		if (cuerpo != null) {
			pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(pedido);
	}

	private static Long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private static String version(ResultActions r) throws Exception {
		return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.version");
	}

	private Escenario armarEscenario() throws Exception {
		String ana = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		Long proyectoId = id(como(ana, post("/api/v1/proyectos"), """
				{"nombre":"Auditoria %s","razonSocial":"Embotelladora del Sur S.A.","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()));
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		como(ana, post("/api/v1/proyectos/" + proyectoId + "/miembros"),
				"{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(bruno.getId())).andExpect(status().isCreated());
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Long ventas = id(como(ana, post("/api/v1/proyectos/" + proyectoId + "/ciclos"), "{\"nombre\":\"Ventas\"}")
				.andExpect(status().isCreated()));
		return new Escenario(fases.get("3.1"), ana, token(bruno), ventas);
	}

	/** Una pregunta en Ventas (en la sección, si viene); con {@code aprobar}, Bruno la aprueba. Devuelve su id. */
	private Long pregunta(Escenario e, String texto, Long seccionId, boolean aprobar) throws Exception {
		String seccion = seccionId == null ? "" : ",\"seccionId\":" + seccionId;
		ResultActions creada = como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"texto\":\"" + texto + "\"" + seccion + "}").andExpect(status().isCreated());
		Long id = id(creada);
		if (aprobar) {
			como(e.bruno(), post("/api/v1/preguntas-cuestionario/" + id + "/aprobar"),
					"{\"version\":\"" + version(creada) + "\"}").andExpect(status().isOk());
		}
		return id;
	}

	private ResultActions responder(Escenario e, Long preguntaId, String respuesta) throws Exception {
		String valor = respuesta == null ? "null" : "\"" + respuesta + "\"";
		return como(e.ana(), put("/api/v1/preguntas-cuestionario/" + preguntaId + "/respuesta"), "{\"respuesta\":" + valor + "}");
	}

	private ResultActions observar(Escenario e, Long cicloId, Long seccionId, String texto, String version) throws Exception {
		return como(e.ana(), put("/api/v1/fases/" + e.fase31() + "/cuestionario/observaciones"),
				"{\"cicloId\":" + cicloId + ",\"seccionId\":" + seccionId + ",\"texto\":" + (texto == null ? "null" : "\"" + texto + "\"")
						+ ",\"version\":" + (version == null ? "null" : "\"" + version + "\"") + "}");
	}

	private String llenado(Escenario e) throws Exception {
		return como(e.ana(), get("/api/v1/fases/" + e.fase31() + "/cuestionario/llenado"), null)
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	@Test
	void soloSeRespondenLasAprobadasYNullBorraLaRespuesta() throws Exception {
		Escenario e = armarEscenario();
		Long pendiente = pregunta(e, "¿Pendiente?", null, false);
		Long aprobada = pregunta(e, "¿Aprobada?", null, true);
		responder(e, pendiente, "SI")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("solo se responden las preguntas aprobadas")));
		responder(e, aprobada, "NO_APLICA")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.respuesta").value("NO_APLICA"))
				.andExpect(jsonPath("$.respondidoPorNombre").value("Ana Quispe"));
		responder(e, aprobada, "SI").andExpect(jsonPath("$.respuesta").value("SI"));
		assertThat(llenado(e)).contains("\"respuesta\":\"SI\"");
		responder(e, aprobada, null).andExpect(status().isOk());
		assertThat((List<?>) JsonPath.read(llenado(e), "$.respuestas")).isEmpty();
	}

	@Test
	void editarElTextoBorraLaRespuestaYRechazarYVolverAAprobarLaConserva() throws Exception {
		Escenario e = armarEscenario();
		Long editada = pregunta(e, "¿Una?", null, true);
		Long revisada = pregunta(e, "¿Dos?", null, true);
		responder(e, editada, "SI").andExpect(status().isOk());
		responder(e, revisada, "NO").andExpect(status().isOk());

		String lista = como(e.ana(), get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario"), null)
				.andReturn().getResponse().getContentAsString();
		String versionEditada = ((List<?>) JsonPath.read(lista, "$[?(@.id == " + editada + ")].version")).getFirst().toString();
		String versionRevisada = ((List<?>) JsonPath.read(lista, "$[?(@.id == " + revisada + ")].version")).getFirst().toString();
		como(e.ana(), put("/api/v1/preguntas-cuestionario/" + editada), "{\"texto\":\"¿Una, corregida?\",\"version\":\"" + versionEditada + "\"}")
				.andExpect(status().isOk());
		String rechazada = como(e.bruno(), post("/api/v1/preguntas-cuestionario/" + revisada + "/rechazar"),
				"{\"motivo\":\"Ambigua\",\"version\":\"" + versionRevisada + "\"}").andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		como(e.bruno(), post("/api/v1/preguntas-cuestionario/" + revisada + "/aprobar"),
				"{\"version\":\"" + JsonPath.read(rechazada, "$.version") + "\"}").andExpect(status().isOk());

		String respuestas = llenado(e);
		assertThat((List<?>) JsonPath.read(respuestas, "$.respuestas[?(@.preguntaId == " + editada + ")]")).isEmpty();
		List<String> deLaRevisada = JsonPath.read(respuestas, "$.respuestas[?(@.preguntaId == " + revisada + ")].respuesta");
		assertThat(deLaRevisada).containsExactly("NO");
	}

	@Test
	void lasObservacionesSonUnaPorGrupoConVersionYUnTextoVacioLasBorra() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"nombre\":\"Facturación\"}").andExpect(status().isCreated()));

		ResultActions primera = observar(e, e.ventas(), seccion, "  Falta la firma del gerente  ", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.texto").value("Falta la firma del gerente"));
		String v1 = version(primera);
		ResultActions segunda = observar(e, e.ventas(), seccion, "Falta la firma del gerente comercial", v1)
				.andExpect(status().isOk());
		observar(e, e.ventas(), seccion, "Con la versión vieja", v1).andExpect(status().isConflict());

		// El grupo sin ciclo y sin sección también tiene una sola, aunque sus claves sean null.
		observar(e, null, null, "Actas sin firmar", null).andExpect(status().isOk());
		observar(e, null, null, "Actas sin firmar de enero", null).andExpect(status().isOk());
		assertThat((List<?>) JsonPath.read(llenado(e), "$.observaciones")).hasSize(2);

		observar(e, e.ventas(), seccion, "   ", version(segunda)).andExpect(status().isOk())
				.andExpect(jsonPath("$.texto").doesNotExist());
		assertThat((List<?>) JsonPath.read(llenado(e), "$.observaciones")).hasSize(1);

		// Una sección de otro ciclo no vale.
		observar(e, null, seccion, "Mal ubicada", null).andExpect(status().isBadRequest());
	}

	@Test
	void borrarUnaSeccionBorraSuObservacion() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"nombre\":\"Facturación\"}").andExpect(status().isCreated()));
		observar(e, e.ventas(), seccion, "Algo", null).andExpect(status().isOk());
		como(e.ana(), delete("/api/v1/secciones-cuestionario/" + seccion), null).andExpect(status().isNoContent());
		assertThat((List<?>) JsonPath.read(llenado(e), "$.observaciones")).isEmpty();
	}

	@Test
	void conLa31RevisadaNoSeRespondeNiSeObservaYElAdministradorQueNoEsMiembroNoEscribe() throws Exception {
		Escenario e = armarEscenario();
		Long aprobada = pregunta(e, "¿Aprobada?", null, true);
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		como(admin, put("/api/v1/preguntas-cuestionario/" + aprobada + "/respuesta"), "{\"respuesta\":\"SI\"}")
				.andExpect(status().isForbidden());
		como(admin, get("/api/v1/fases/" + e.fase31() + "/cuestionario/llenado"), null).andExpect(status().isOk());

		jdbcTemplate.update("UPDATE fase SET estado = 'REVISADO' WHERE id = ?", e.fase31());
		responder(e, aprobada, "SI").andExpect(status().isConflict());
		observar(e, e.ventas(), null, "Algo", null).andExpect(status().isConflict());
	}

	@Test
	void elWordTraeSoloLasAprobadasConLaNumeracionDeLaPantallaYLasObservaciones() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"nombre\":\"Facturación\"}").andExpect(status().isCreated()));
		Long sinSeccion = pregunta(e, "¿Se concilian las ventas?", null, true);
		pregunta(e, "¿Pendiente, no sale?", null, false);
		Long enSeccion = pregunta(e, "¿Se emite factura por cada venta?", seccion, true);
		responder(e, sinSeccion, "NO").andExpect(status().isOk());
		responder(e, enSeccion, "SI").andExpect(status().isOk());
		observar(e, e.ventas(), seccion, "Revisar las notas de crédito", null).andExpect(status().isOk());

		byte[] archivo = como(e.ana(), get("/api/v1/fases/" + e.fase31() + "/cuestionario/llenado.docx")
						.accept(MediaType.APPLICATION_JSON), null)
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString(".docx")))
				.andReturn().getResponse().getContentAsByteArray();

		try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(archivo))) {
			List<XWPFTable> tablas = doc.getTables();
			assertThat(tablas).hasSize(2);
			// Sin sección primero: la aprobada es la 1 y la pendiente no sale.
			assertThat(tablas.get(0).getRows()).hasSize(2);
			assertThat(tablas.get(0).getRow(1).getCell(0).getText()).isEqualTo("1");
			assertThat(tablas.get(0).getRow(1).getCell(1).getText()).isEqualTo("¿Se concilian las ventas?");
			assertThat(tablas.get(0).getRow(1).getCell(3).getText()).isEqualTo("X");
			assertThat(tablas.get(0).getRow(1).getCell(2).getText()).isEmpty();
			// La de la sección es la 2, con el Sí marcado.
			assertThat(tablas.get(1).getRow(1).getCell(0).getText()).isEqualTo("2");
			assertThat(tablas.get(1).getRow(1).getCell(2).getText()).isEqualTo("X");
			String texto = doc.getParagraphs().stream().map(XWPFParagraph::getText).collect(Collectors.joining("\n"));
			assertThat(texto)
					.contains("CUESTIONARIO DE CONTROL INTERNO")
					.contains("Embotelladora del Sur S.A.")
					.contains("2 de 2 preguntas respondidas")
					.contains("Ciclo: Ventas")
					.contains("Facturación")
					.contains("Observaciones: Revisar las notas de crédito")
					.contains("Observaciones: sin observaciones.");
		}
	}
}
