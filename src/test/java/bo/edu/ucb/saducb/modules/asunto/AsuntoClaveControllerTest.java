package bo.edu.ucb.saducb.modules.asunto;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Los asuntos clave de auditoría de la 5.1 (V53, B7 del Dr. Mendoza): varios por proyecto, cada uno con un título y
 * tres campos. Un CRUD como el programa de la 5.3: solo en su sub-fase, con versión, la pasa a «En proceso», y con la
 * sub-fase revisada ya no se toca.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AsuntoClaveControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private record Escenario(String token, Long proyectoId, Map<String, Long> fases) {

		Long fase(String codigo) {
			return fases.get(codigo);
		}
	}

	@Test
	void crearListarEditarYBorrar() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, """
				{"titulo":"  Reconocimiento   de ingresos por contratos ","practicaEmpresa":"Reconoce al facturar.",\
				"criterioNormativo":"  NIIF 15: a medida que se satisfacen las obligaciones. ","respuestaAuditor":"   "}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.titulo").value("Reconocimiento de ingresos por contratos"))
				.andExpect(jsonPath("$.practicaEmpresa").value("Reconoce al facturar."))
				.andExpect(jsonPath("$.criterioNormativo").value("NIIF 15: a medida que se satisfacen las obligaciones."))
				// En blanco es «todavía no se escribió».
				.andExpect(jsonPath("$.respuestaAuditor").value(Matchers.nullValue()))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String version = JsonPath.read(cuerpo, "$.version");
		crear(e, "{\"titulo\":\"Valuación del inventario\"}").andExpect(status().isCreated());

		// En el orden en que se escribieron; y la 5.1 pasó a «En proceso».
		listar(e).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].id").value(id))
				.andExpect(jsonPath("$[1].titulo").value("Valuación del inventario"));
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.1")).header("Authorization", bearer(e)))
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"));

		editar(e, id, """
				{"titulo":"Reconocimiento de ingresos","respuestaAuditor":"Prueba de corte de los contratos.","version":"%s"}"""
				.formatted(version))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.respuestaAuditor").value("Prueba de corte de los contratos."))
				.andExpect(jsonPath("$.practicaEmpresa").value(Matchers.nullValue()));

		mockMvc.perform(delete("/api/v1/asuntos-clave/" + id).header("Authorization", bearer(e)))
				.andExpect(status().isNoContent());
		listar(e).andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void elTituloEsObligatorioYLosCamposTienenTope() throws Exception {
		Escenario e = armar();
		crear(e, "{\"titulo\":\"   \",\"practicaEmpresa\":\"Algo\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("titulo:")));
		crear(e, "{\"titulo\":\"%s\"}".formatted("x".repeat(201)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("titulo:")));
		crear(e, "{\"titulo\":\"%s\"}".formatted("x".repeat(200))).andExpect(status().isCreated());
		crear(e, "{\"titulo\":\"Largo\",\"respuestaAuditor\":\"%s\"}".formatted("x".repeat(5001)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("respuestaAuditor:")));
	}

	@Test
	void soloExisteEnLaSubFase51() throws Exception {
		Escenario e = armar();
		for (String otra : List.of("5.3", "4.3")) {
			mockMvc.perform(post("/api/v1/fases/" + e.fase(otra) + "/asuntos-clave")
							.header("Authorization", bearer(e))
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"titulo\":\"Algo\"}"))
					.andExpect(status().isBadRequest());
			mockMvc.perform(get("/api/v1/fases/" + e.fase(otra) + "/asuntos-clave").header("Authorization", bearer(e)))
					.andExpect(status().isBadRequest());
		}
	}

	@Test
	void editarConVersionViejaDa409YNoEscribe() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"titulo\":\"Original\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String version = JsonPath.read(cuerpo, "$.version");

		editar(e, id, "{\"titulo\":\"Primera edición\",\"version\":\"%s\"}".formatted(version)).andExpect(status().isOk());
		editar(e, id, "{\"titulo\":\"Pisaría la primera\",\"version\":\"%s\"}".formatted(version))
				.andExpect(status().isConflict());
		listar(e).andExpect(jsonPath("$[0].titulo").value("Primera edición"));
	}

	// Revisada, la 5.1 ya no se toca (V37): el socio aprueba lo mismo que el revisor revisó.
	@Test
	void conLaSubFaseRevisadaNoSeEscribe() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"titulo\":\"Antes de revisar\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		Usuario revisor = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/preparar").header("Authorization", bearer(e)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/revisar")
						.header("Authorization", "Bearer " + token(revisor.getEmail())))
				.andExpect(status().isOk());

		crear(e, "{\"titulo\":\"Después de revisar\"}").andExpect(status().isConflict());
		editar(e, id, "{\"titulo\":\"Cambiado\"}").andExpect(status().isConflict());
		mockMvc.perform(delete("/api/v1/asuntos-clave/" + id).header("Authorization", bearer(e)))
				.andExpect(status().isConflict());
		listar(e).andExpect(jsonPath("$[0].titulo").value("Antes de revisar"));
	}

	// Aceptar una sugerencia de la IA (V56): la justificación es obligatoria, y la procedencia se fija al crear.
	@Test
	void aceptarDeLaIaExigeJustificacionYLaProcedenciaNoCambiaAlEditar() throws Exception {
		Escenario e = armar();
		crear(e, """
				{"titulo":"Provisiones por juicios","sugeridoPorIa":true,"justificacionAceptacion":"corta"}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.containsString("justificacionAceptacion")));

		String cuerpo = crear(e, """
				{"titulo":"Provisiones por juicios","fuente":"Asuntos Clave de Auditoria","sugeridoPorIa":true,				"sinRespaldoNormativo":false,"justificacionAceptacion":"La empresa tiene tres juicios laborales abiertos."}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(false))
				.andExpect(jsonPath("$.fuente").value("Asuntos Clave de Auditoria"))
				.andExpect(jsonPath("$.justificacionAceptacion").value("La empresa tiene tres juicios laborales abiertos."))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

		// Editar no le quita la marca ni se la cambia, aunque se mande otra cosa; la fuente sí se edita.
		editar(e, id, """
				{"titulo":"Provisiones por juicios laborales","fuente":"NIA 701","sugeridoPorIa":false,				"sinRespaldoNormativo":true,"version":"%s"}""".formatted(JsonPath.<String>read(cuerpo, "$.version")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(false))
				.andExpect(jsonPath("$.fuente").value("NIA 701"))
				.andExpect(jsonPath("$.justificacionAceptacion").value("La empresa tiene tres juicios laborales abiertos."));

		// A mano no hay procedencia que marcar, aunque se mande.
		crear(e, """
				{"titulo":"Continuidad","sinRespaldoNormativo":true,"justificacionAceptacion":"no se guarda"}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(false))
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(false))
				.andExpect(jsonPath("$.justificacionAceptacion").value(Matchers.nullValue()));
		crear(e, "{\"titulo\":\"Otro\",\"fuente\":\"%s\"}".formatted("x".repeat(201)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void noMiembroRecibe403EnTodo() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"titulo\":\"Propio\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String ajeno = "Bearer " + token(crearUsuario().getEmail());

		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave").header("Authorization", ajeno))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave")
						.header("Authorization", ajeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"titulo\":\"Ajeno\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/asuntos-clave/" + id)
						.header("Authorization", ajeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"titulo\":\"Ajeno\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/asuntos-clave/" + id).header("Authorization", ajeno))
				.andExpect(status().isForbidden());
		// Uno que no existe responde igual que uno ajeno: no se revela qué ids existen.
		mockMvc.perform(delete("/api/v1/asuntos-clave/999999999").header("Authorization", bearer(e)))
				.andExpect(status().isForbidden());
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions listar(Escenario e) throws Exception {
		return mockMvc.perform(get("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave").header("Authorization", bearer(e)));
	}

	private ResultActions crear(Escenario e, String json) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("5.1") + "/asuntos-clave")
				.header("Authorization", bearer(e))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions editar(Escenario e, Long id, String json) throws Exception {
		return mockMvc.perform(put("/api/v1/asuntos-clave/" + id)
				.header("Authorization", bearer(e))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private static String bearer(Escenario e) {
		return "Bearer " + e.token();
	}

	private Escenario armar() throws Exception {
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
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(token, proyectoId, fases);
	}

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Asuntos");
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
