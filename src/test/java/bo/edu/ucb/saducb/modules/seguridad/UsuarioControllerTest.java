package bo.edu.ucb.saducb.modules.seguridad;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class UsuarioControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private String crearUsuarioYObtenerToken(RolSistema rol) throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rol);
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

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

	// /usuarios está restringido a SUPERADMIN — un usuario con rolSistema=USUARIO recibe 403.
	@Test
	void listarComoUsuarioNormalDevuelve403() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.USUARIO);

		mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	// Con rolSistema=SUPERADMIN, /usuarios responde 200 (el mismo endpoint que el test anterior rechazó).
	@Test
	void listarComoSuperadminDevuelve200() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);

		mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	// SUPERADMIN puede crear usuarios directamente vía POST /usuarios (no solo por auto-registro).
	@Test
	void crearUsuarioComoSuperadmin() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		String nuevoEmail = "test-" + UUID.randomUUID() + "@ucb.edu.bo";

		String crearJson = """
				{"nombre":"Nuevo Junior","email":"%s","password":"%s","rolSistema":"USUARIO"}"""
				.formatted(nuevoEmail, PASSWORD);

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(nuevoEmail));
	}

	// DELETE /usuarios/{id} es borrado lógico (activo=false), no físico — el usuario ya no puede loguearse después.
	@Test
	void eliminarUsuarioLoDesactivaYNoPuedeLoguearseMas() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		String emailObjetivo = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario objetivo = new Usuario();
		objetivo.setNombre("Usuario a eliminar");
		objetivo.setEmail(emailObjetivo);
		objetivo.setPasswordHash(passwordEncoder.encode(PASSWORD));
		objetivo.setRolSistema(RolSistema.USUARIO);
		objetivo.setActivo(true);
		usuarioRepository.save(objetivo);

		mockMvc.perform(delete("/api/v1/usuarios/" + objetivo.getId())
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());

		String loginJson = """
				{"email":"%s","password":"%s"}""".formatted(emailObjetivo, PASSWORD);
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson))
				.andExpect(status().isUnauthorized());
	}

	// Mismo @PasswordSegura que /auth/register aplica al alta por SUPERADMIN — solo letras rechaza
	// con 400, con el error asociado al campo "password".
	@Test
	void crearUsuarioConPasswordSoloLetrasDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		String crearJson = """
				{"nombre":"Nuevo Junior","email":"%s","password":"abcdefgh","rolSistema":"USUARIO"}"""
				.formatted("test-" + UUID.randomUUID() + "@ucb.edu.bo");

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("password:")));
	}

	// Mismo criterio, solo números.
	@Test
	void crearUsuarioConPasswordSoloNumerosDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		String crearJson = """
				{"nombre":"Nuevo Junior","email":"%s","password":"12345678","rolSistema":"USUARIO"}"""
				.formatted("test-" + UUID.randomUUID() + "@ucb.edu.bo");

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isBadRequest());
	}

	// 7 caracteres rechaza con 400 aunque tenga letra y número.
	@Test
	void crearUsuarioConPasswordDe7CaracteresDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		String crearJson = """
				{"nombre":"Nuevo Junior","email":"%s","password":"abc1234","rolSistema":"USUARIO"}"""
				.formatted("test-" + UUID.randomUUID() + "@ucb.edu.bo");

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isBadRequest());
	}

	// Los bordes exactos (8 y 72 caracteres) se aceptan. El máximo es 72, no 100: es el límite real
	// de BCryptPasswordEncoder (ver PasswordSeguraValidator).
	@Test
	void crearUsuarioConPasswordDeExactamente8Y72CaracteresDevuelve201() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);

		String crearJson8 = """
				{"nombre":"Nuevo Junior","email":"%s","password":"abcdefg1","rolSistema":"USUARIO"}"""
				.formatted("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson8))
				.andExpect(status().isCreated());

		String password72 = "a1".repeat(36);
		String crearJson72 = """
				{"nombre":"Nuevo Junior","email":"%s","password":"%s","rolSistema":"USUARIO"}"""
				.formatted("test-" + UUID.randomUUID() + "@ucb.edu.bo", password72);
		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson72))
				.andExpect(status().isCreated());
	}
}
