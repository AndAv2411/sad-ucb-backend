package bo.edu.ucb.saducb.modules.riesgo;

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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Factores de riesgo de fraude de la NIA 240 en la 4.3 (V72, aprobados por el Dr. Mendoza el 2026-11-11). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class EvaluacionFraudeControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private record Escenario(String token, Long fase43, Long fase41, Long proyectoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Fraude");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);
		String login = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(login, "$.accessToken");
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"SOCIO","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Long fase43 = fases.stream().filter(f -> "4.3".equals(f.getCodigo())).findFirst().orElseThrow().getId();
		Long fase41 = fases.stream().filter(f -> "4.1".equals(f.getCodigo())).findFirst().orElseThrow().getId();
		return new Escenario(token, fase43, fase41, proyectoId);
	}

	private String guardar(Escenario e, String body, int estado) throws Exception {
		return mockMvc.perform(put("/api/v1/fases/" + e.fase43() + "/fraude")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(estado))
				.andReturn().getResponse().getContentAsString();
	}

	// Antes de guardar: el catálogo completo, en su orden y agrupado como en la norma, sin respuestas ni versión.
	@Test
	void antesDeGuardarDevuelveLosDiecinueveFactoresSinResponder() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.fase43() + "/fraude").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.factores.length()").value(19))
				.andExpect(jsonPath("$.factores[0].codigo").value("I1"))
				.andExpect(jsonPath("$.factores[0].grupoNombre").value("Incentivos o presiones"))
				.andExpect(jsonPath("$.factores[6].grupo").value("OPORTUNIDADES"))
				.andExpect(jsonPath("$.factores[13].grupo").value("ACTITUDES"))
				.andExpect(jsonPath("$.factores[0].respuesta").doesNotExist())
				.andExpect(jsonPath("$.version").doesNotExist());
	}

	// Guardar: las respuestas por código, la observación sin blancos sobrantes y la conclusión; un factor sin respuesta
	// ni observación no se guarda. La sub-fase pasa a «En proceso» y la versión devuelta sirve para el siguiente guardado.
	@Test
	void guardaRespuestasYConclusionYLaVersionSirveParaVolverAGuardar() throws Exception {
		Escenario e = armarEscenario();
		String body = guardar(e, """
				{"respuestas":[{"codigo":"I3","respuesta":"SI","observacion":"  Préstamo con metas de utilidad.  "},
				{"codigo":"O6","respuesta":"NO"},{"codigo":"A5","respuesta":null,"observacion":"  "}],
				"conclusion":"Riesgo de fraude moderado por la presión de los bancos."}""", 200);
		String version = JsonPath.read(body, "$.version");

		mockMvc.perform(get("/api/v1/fases/" + e.fase43() + "/fraude").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.factores[2].codigo").value("I3"))
				.andExpect(jsonPath("$.factores[2].respuesta").value("SI"))
				.andExpect(jsonPath("$.factores[2].observacion").value("Préstamo con metas de utilidad."))
				.andExpect(jsonPath("$.factores[11].codigo").value("O6"))
				.andExpect(jsonPath("$.factores[11].respuesta").value("NO"))
				.andExpect(jsonPath("$.factores[17].respuesta").doesNotExist())
				.andExpect(jsonPath("$.conclusion").value("Riesgo de fraude moderado por la presión de los bancos."));
		mockMvc.perform(get("/api/v1/fases/" + e.fase43()).header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.estado").value("EN_PROCESO"));

		guardar(e, """
				{"respuestas":[{"codigo":"I3","respuesta":"NO_APLICA"}],"conclusion":null,"version":"%s"}"""
				.formatted(version), 200);
		mockMvc.perform(get("/api/v1/fases/" + e.fase43() + "/fraude").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.factores[2].respuesta").value("NO_APLICA"))
				.andExpect(jsonPath("$.factores[11].respuesta").doesNotExist())
				.andExpect(jsonPath("$.conclusion").doesNotExist());
	}

	// Una versión vieja no pisa lo que otro guardó después.
	@Test
	void versionDesactualizadaDaConflicto() throws Exception {
		Escenario e = armarEscenario();
		String version = JsonPath.read(guardar(e, """
				{"respuestas":[{"codigo":"I1","respuesta":"SI"}]}""", 200), "$.version");
		guardar(e, """
				{"respuestas":[{"codigo":"I1","respuesta":"NO"}],"version":"%s"}""".formatted(version), 200);
		guardar(e, """
				{"respuestas":[{"codigo":"I1","respuesta":"NO_APLICA"}],"version":"%s"}""".formatted(version), 409);
	}

	@Test
	void factorDesconocidoORepetidoDa400() throws Exception {
		Escenario e = armarEscenario();
		guardar(e, """
				{"respuestas":[{"codigo":"Z9","respuesta":"SI"}]}""", 400);
		guardar(e, """
				{"respuestas":[{"codigo":"I1","respuesta":"SI"},{"codigo":"I1","respuesta":"NO"}]}""", 400);
	}

	// Los factores de fraude son de la 4.3: en otra sub-fase, 400 al leer y al guardar.
	@Test
	void otraSubFaseDa400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.fase41() + "/fraude").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
		mockMvc.perform(put("/api/v1/fases/" + e.fase41() + "/fraude")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"respuestas\":[]}"))
				.andExpect(status().isBadRequest());
	}

	// Quien no es miembro del proyecto no lo ve.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Escenario otro = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.fase43() + "/fraude").header("Authorization", "Bearer " + otro.token()))
				.andExpect(status().isForbidden());
	}
}
