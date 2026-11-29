package bo.edu.ucb.saducb.modules.ciclo;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CicloAuditoriaControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Ciclo");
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

	private String cicloJson(String nombre) {
		return """
				{"nombre":"%s","descripcion":"Ciclo de negocio"}""".formatted(nombre);
	}

	// La lista de ciclos de un proyecto recien creado esta vacia.
	@Test
	void listaVaciaAntesDeCrear() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/ciclos").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Crear un ciclo lo agrega al listado del proyecto.
	@Test
	void crearCiclo() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("Compras")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nombre").value("Compras"))
				.andExpect(jsonPath("$.proyectoId").value(e.proyectoId()));
	}

	// No se puede crear dos ciclos con el mismo nombre en el mismo proyecto — 409.
	@Test
	void nombreDuplicadoDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(cicloJson("Ventas")));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("Ventas")))
				.andExpect(status().isConflict());
	}

	// PUT edita un ciclo existente por su propio id (no anidado bajo el proyecto).
	@Test
	void actualizarCiclo() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("Nomina")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long cicloId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/ciclos/" + cicloId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("Nomina y beneficios")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Nomina y beneficios"));
	}

	// DELETE saca el ciclo del listado del proyecto (no toca evidencia, eso se prueba en EvidenciaControllerTest).
	@Test
	void eliminarCiclo() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("A borrar")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long cicloId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/ciclos/" + cicloId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/ciclos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Un usuario ajeno al proyecto no puede listar ni editar sus ciclos — 403 en ambas rutas.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/ciclos").header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("x")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long cicloId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/ciclos/" + cicloId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("y")))
				.andExpect(status().isForbidden());
	}

	// Revisión del 2026-11-29 (#4): borrar un ciclo solo se frenaba si tenía preguntas y la 3.1 estaba revisada. Con la
	// 3.2, la 4.3 o la 5.3 aprobadas, el borrado se llevaba en cascada lo aprobado (revisión del flujograma, secciones,
	// observaciones, el entendimiento del ciclo) y dejaba sin ciclo los riesgos y procedimientos. Ahora, si una sub-fase
	// revisada o aprobada usa el ciclo, ni se borra ni se renombra; la descripción sí se puede cambiar.
	@Test
	void unCicloQueUsaUnaSubfaseRevisadaNoSeBorraNiSeRenombra() throws Exception {
		Escenario e = armarEscenario();
		Long usado = crearCiclo(e, "Ventas");
		Long libre = crearCiclo(e, "Sin usar");
		jdbcTemplate.update("UPDATE ciclo_auditoria SET narrativa_proceso = 'El área comercial factura…' WHERE id = ?", usado);
		jdbcTemplate.update("UPDATE fase SET estado = 'APROBADO' WHERE proyecto_id = ? AND codigo = '3.2'", e.proyectoId());

		mockMvc.perform(delete("/api/v1/ciclos/" + usado).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Ciclo en uso"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("3.2")));
		mockMvc.perform(put("/api/v1/ciclos/" + usado)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson("Ventas y cobranzas")))
				.andExpect(status().isConflict());
		// Cambiar solo la descripción no altera lo aprobado.
		mockMvc.perform(put("/api/v1/ciclos/" + usado)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Ventas\",\"descripcion\":\"Otra descripción\"}"))
				.andExpect(status().isOk());
		// Un ciclo que ninguna sub-fase revisada usa se borra igual que siempre.
		mockMvc.perform(delete("/api/v1/ciclos/" + libre).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());
	}

	private Long crearCiclo(Escenario e, String nombre) throws Exception {
		String creado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cicloJson(nombre)))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(creado, "$.id")).longValue();
	}
}
