package bo.edu.ucb.saducb.modules.dashboard;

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
class DashboardControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Dashboard");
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

	private void crearProyecto(String token, String nombre) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre);
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());
	}

	// El dashboard agrega en un solo endpoint proyectos recientes, contadores por estado y notificaciones no leídas, autoscoped al usuario.
	@Test
	void dashboardDevuelveContadoresYProyectosRecientesDelUsuario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario.getEmail());

		crearProyecto(token, "Proyecto Dashboard 1");
		crearProyecto(token, "Proyecto Dashboard 2");

		mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.proyectosRecientes.length()").value(2))
				.andExpect(jsonPath("$.contadoresPorEstado.POR_INICIAR").value(2))
				.andExpect(jsonPath("$.notificacionesNoLeidas").value(0));
	}

	// /dashboard sin token rechaza con 401.
	@Test
	void dashboardSinTokenDevuelve401() throws Exception {
		mockMvc.perform(get("/api/v1/dashboard")).andExpect(status().isUnauthorized());
	}
}
