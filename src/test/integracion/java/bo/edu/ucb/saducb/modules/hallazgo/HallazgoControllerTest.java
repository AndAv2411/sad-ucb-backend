package bo.edu.ucb.saducb.modules.hallazgo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class HallazgoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Hallazgo");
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

	private record Escenario(String token, Long proyectoId) {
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
		return new Escenario(token, proyectoId);
	}

	private String hallazgoJson(String condicion) {
		return """
				{"condicion":"%s","criterio":"NIA 315","causa":"Falta de control",\
				"efecto":"Riesgo de incorreccion","recomendacion":"Reforzar el control interno"}"""
				.formatted(condicion);
	}

	// La lista de hallazgos de un proyecto recien creado esta vacia.
	@Test
	void listaVaciaAntesDeCrear() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Cualquier miembro del proyecto (no solo un revisor) puede crear un hallazgo.
	@Test
	void crearHallazgo() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("Saldo sin conciliar")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.condicion").value("Saldo sin conciliar"))
				.andExpect(jsonPath("$.creadoPor").isNumber());
	}

	// PUT edita un hallazgo existente por su propio id (no anidado bajo el proyecto).
	@Test
	void actualizarHallazgo() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("Version inicial")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long hallazgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/hallazgos/" + hallazgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("Version corregida")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.condicion").value("Version corregida"));
	}

	// V67: el impacto y la marca de debilidad de control interno se guardan y se releen; sin ellos, null y false.
	@Test
	void impactoYDebilidadDeControlInterno() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("Sin impacto")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.impacto").doesNotExist())
				.andExpect(jsonPath("$.debilidadControlInterno").value(false))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long hallazgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/hallazgos/" + hallazgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"condicion":"Sin impacto","impacto":"ALTO","debilidadControlInterno":true}"""))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$[0].impacto").value("ALTO"))
				.andExpect(jsonPath("$[0].debilidadControlInterno").value(true));

		mockMvc.perform(put("/api/v1/hallazgos/" + hallazgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"condicion":"Sin impacto","impacto":"ENORME"}"""))
				.andExpect(status().isBadRequest());
	}

	// DELETE saca el hallazgo del listado del proyecto.
	@Test
	void eliminarHallazgo() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("A borrar")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long hallazgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/hallazgos/" + hallazgoId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Un usuario ajeno al proyecto no puede listar ni editar sus hallazgos — 403 en ambas rutas.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos").header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("x")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long hallazgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/hallazgos/" + hallazgoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(hallazgoJson("y")))
				.andExpect(status().isForbidden());
	}
}
