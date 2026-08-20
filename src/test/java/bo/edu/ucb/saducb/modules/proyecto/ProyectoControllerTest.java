package bo.edu.ucb.saducb.modules.proyecto;

import static org.assertj.core.api.Assertions.assertThat;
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
class ProyectoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario(RolSistema rolSistema) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rolSistema);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rolSistema);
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

	private Long crearProyecto(String token, String rolCreador, String miembrosJson) throws Exception {
		String body = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa de Prueba S.A.","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","rolCreador":"%s","miembros":%s}"""
				.formatted(UUID.randomUUID(), rolCreador, miembrosJson);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	@Test
	void crearProyectoSiembraFasesYAgregaCreadorComoMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());

		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$[0].fases.length()").value(2))
				.andExpect(jsonPath("$[4].fases.length()").value(1))
				.andExpect(jsonPath("$[0].fases[0].estado").doesNotExist());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].usuarioId").value(creador.getId()))
				.andExpect(jsonPath("$[0].rol").value("SENIOR"));
	}

	@Test
	void noMiembroRecibe403EnGetYPut() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario ajeno = crearUsuario(RolSistema.USUARIO);
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String updateJson = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":100,"moneda":"BOB"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isForbidden());
	}

	@Test
	void miembroOperativoPuedeEditarProyectoYAgregarMiembros() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		String updateJson = """
				{"nombre":"Nombre editado","razonSocial":"Razon editada","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":800,"moneda":"USD"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Nombre editado"));

		Usuario nuevoMiembro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"SUPERVISOR"}""".formatted(nuevoMiembro.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());
	}

	@Test
	void superadminAccedeSinSerMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario admin = crearUsuario(RolSistema.SUPERADMIN);
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk());
	}

	@Test
	void listarProyectosFiltraPorMembresiaYSuperadminVeTodos() throws Exception {
		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		String marcaA = "marca-a-" + UUID.randomUUID();
		crearProyectoConNombre(tokenA, marcaA);

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		String tokenB = token(userB.getEmail());
		String marcaB = "marca-b-" + UUID.randomUUID();
		crearProyectoConNombre(tokenB, marcaB);

		String listaA = mockMvc.perform(
						get("/api/v1/proyectos?size=200").header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listaA).contains(marcaA);
		assertThat(listaA).doesNotContain(marcaB);

		Usuario admin = crearUsuario(RolSistema.SUPERADMIN);
		String listaAdmin = mockMvc.perform(
						get("/api/v1/proyectos?size=200").header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listaAdmin).contains(marcaA);
		assertThat(listaAdmin).contains(marcaB);
	}

	private void crearProyectoConNombre(String token, String nombre) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre);
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());
	}

	@Test
	void agregarMiembroDuplicadoConflicto_cambiarRol_quitarMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		Usuario otro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"JUNIOR"}""".formatted(otro.getId());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isConflict());

		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SENIOR"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rol").value("SENIOR"));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void eliminarProyectoRequiereRevisor() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(revisor.getEmail())))
				.andExpect(status().isNoContent());
	}

	@Test
	void crearProyectoConFechasInvalidasDevuelve400() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		String body = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-06-30","fechaFin":"2026-01-01",\
				"horasPresupuestadas":100,"moneda":"BOB","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}
}
