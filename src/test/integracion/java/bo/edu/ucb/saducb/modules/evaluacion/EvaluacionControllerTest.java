package bo.edu.ucb.saducb.modules.evaluacion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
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
class EvaluacionControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Evaluacion");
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

	/** Proyecto con un revisor (GERENTE) y un operativo (JUNIOR) agregados. */
	private record Escenario(Long proyectoId, String tokenRevisor, String tokenOperativo, Long operativoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario creador = crearUsuario();
		String tokenCreador = token(creador.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + tokenCreador)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		Usuario operativo = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + tokenCreador)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"JUNIOR\"}".formatted(operativo.getId())));

		return new Escenario(proyectoId, tokenCreador, token(operativo.getEmail()), operativo.getId());
	}

	private String calificarJson(Long usuarioId, String nota) {
		return """
				{"usuarioId":%d,"nota":%s,"comentario":"Buen desempeño"}""".formatted(usuarioId, nota);
	}

	// Un revisor (GERENTE/SUPERVISOR) puede calificar a un miembro del proyecto.
	@Test
	void revisorCalificaAUnMiembro() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(e.operativoId(), "85.50")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nota").value(85.50));
	}

	// Un operativo (no revisor) no puede calificar — 403.
	@Test
	void operativoNoPuedeCalificar() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenOperativo())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(e.operativoId(), "50.00")))
				.andExpect(status().isForbidden());
	}

	// Volver a calificar al mismo usuario en el mismo proyecto actualiza la nota existente (upsert),
	// no crea una fila duplicada — el esquema tiene UNIQUE(proyecto_id, usuario_id).
	@Test
	void recalificarActualizaLaNotaExistente() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
				.header("Authorization", "Bearer " + e.tokenRevisor())
				.contentType(MediaType.APPLICATION_JSON)
				.content(calificarJson(e.operativoId(), "60.00")));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(e.operativoId(), "95.00")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nota").value(95.00));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].nota").value(95.00));
	}

	// Se permite el 100 exacto (NUMERIC(5,2) ampliado desde el (4,2) original) y se rechaza una nota fuera de 0-100.
	@Test
	void notaCienEsValidaYFueraDeRangoRechaza400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(e.operativoId(), "100.00")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nota").value(100.00));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(e.operativoId(), "150.00")))
				.andExpect(status().isBadRequest());
	}

	// V73: con la rúbrica, la nota es la suma de los cuatro criterios (y la nota enviada se ignora); un criterio fuera
	// de 0-25 o sin ninguno de los dos da 400.
	@Test
	void conLaRubricaLaNotaEsLaSumaDeLosCriterios() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"usuarioId":%d,"nota":10,"puntajes":{"conocimiento":25,"papeles":20,"equipo":22.5,"plazos":15},\
								"comentario":"Buen trabajo"}""".formatted(e.operativoId())))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nota").value(82.50))
				.andExpect(jsonPath("$.puntajes.conocimiento").value(25))
				.andExpect(jsonPath("$.puntajes.equipo").value(22.5));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(jsonPath("$[0].nota").value(82.50))
				.andExpect(jsonPath("$[0].puntajes.plazos").value(15.00));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"usuarioId":%d,"puntajes":{"conocimiento":26,"papeles":20,"equipo":20,"plazos":20}}"""
								.formatted(e.operativoId())))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d}".formatted(e.operativoId())))
				.andExpect(status().isBadRequest());
	}

	// GET también exige revisor, igual que POST — son notas del equipo, no algo que un miembro
	// operativo deba poder leer sobre sus compañeros llamando a la API directo.
	@Test
	void revisorPuedeVerLasEvaluaciones() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
				.header("Authorization", "Bearer " + e.tokenRevisor())
				.contentType(MediaType.APPLICATION_JSON)
				.content(calificarJson(e.operativoId(), "70.00")));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones").header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Un operativo (no revisor) no puede leer las evaluaciones — 403, mismo criterio que el POST.
	@Test
	void operativoNoPuedeVerLasEvaluacionesDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
				.header("Authorization", "Bearer " + e.tokenRevisor())
				.contentType(MediaType.APPLICATION_JSON)
				.content(calificarJson(e.operativoId(), "70.00")));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones").header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isForbidden());
	}

	// usuarioId inexistente: la FK de evaluacion.usuario_id reventaba con un 500 crudo
	// (DataIntegrityViolationException) antes de esta validación — ahora 404 controlado.
	@Test
	void calificarConUsuarioIdInexistenteDevuelve404() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones")
						.header("Authorization", "Bearer " + e.tokenRevisor())
						.contentType(MediaType.APPLICATION_JSON)
						.content(calificarJson(999999999L, "50.00")))
				.andExpect(status().isNotFound());
	}
}
