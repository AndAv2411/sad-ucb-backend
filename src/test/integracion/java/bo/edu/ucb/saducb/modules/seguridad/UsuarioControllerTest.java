package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.common.audit.AuditoriaLog;
import bo.edu.ucb.saducb.common.audit.AuditoriaLogRepository;
import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import bo.edu.ucb.saducb.modules.notificacion.repository.NotificacionRepository;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
// Estas pruebas crean cuentas con /auth/register, que desde el 2026-11-29 está apagado por defecto (ver
// RegistroSoloConGoogleTest): acá se enciende.
@SpringBootTest(properties = "sad-ucb.registro.con-password=true")
@AutoConfigureMockMvc
class UsuarioControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private AuditoriaLogRepository auditoriaLogRepository;

	@Autowired
	private NotificacionRepository notificacionRepository;

	private String crearUsuarioYObtenerToken(RolSistema rol) throws Exception {
		return crearUsuarioYObtenerIdYToken(rol).token();
	}

	private record UsuarioIdYToken(Long id, String token) {
	}

	private UsuarioIdYToken crearUsuarioYObtenerIdYToken(RolSistema rol) throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rol);
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		usuario = usuarioRepository.save(usuario);

		String loginJson = """
				{"email":"%s","password":"%s"}""".formatted(email, PASSWORD);
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String token = JsonPath.read(body, "$.accessToken");
		return new UsuarioIdYToken(usuario.getId(), token);
	}

	// La base de Testcontainers se comparte entre clases de test dentro de una misma corrida (contexto
	// de Spring cacheado), así que cada test de búsqueda usa un marcador único (UUID) en nombre o email
	// para no matchear usuarios creados por otros tests — evita falsos positivos/negativos por datos
	// ajenos ya presentes en la tabla.
	private Usuario crearUsuarioPlano(String nombre, String email, boolean activo) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre);
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(activo);
		return usuarioRepository.save(usuario);
	}

	// /usuarios está restringido a ADMINISTRADOR — un usuario con rolSistema=USUARIO recibe 403.
	@Test
	void listarComoUsuarioNormalDevuelve403() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.USUARIO);

		mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	// Con rolSistema=ADMINISTRADOR, /usuarios responde 200 (el mismo endpoint que el test anterior rechazó).
	@Test
	void listarComoAdministradorDevuelve200() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	// ADMINISTRADOR puede crear usuarios directamente vía POST /usuarios (no solo por auto-registro).
	@Test
	void crearUsuarioComoAdministrador() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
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

	// El alta por ADMINISTRADOR aplica la misma regla que el registro: un email existente escrito con otra
	// capitalización es duplicado.
	@Test
	void crearUsuarioConUnEmailExistenteEnOtraCapitalizacionDevuelve409() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		crearUsuarioPlano("Existente", email, true);

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Duplicado","email":"%s","password":"%s","rolSistema":"USUARIO"}"""
								.formatted(email.toUpperCase(), PASSWORD)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Email duplicado"));
	}

	// Reescribir el propio email con otra capitalización no es cambiarlo: no choca consigo mismo y queda en minúsculas.
	@Test
	void actualizarConElPropioEmailEnMayusculasNoEsDuplicado() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario objetivo = crearUsuarioPlano("Objetivo", email, true);

		mockMvc.perform(put("/api/v1/usuarios/" + objetivo.getId())
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(actualizarJson("Objetivo", email.toUpperCase(), RolSistema.USUARIO, true)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	// DELETE /usuarios/{id} es borrado lógico (activo=false), no físico — el usuario ya no puede loguearse después.
	@Test
	void eliminarUsuarioLoDesactivaYNoPuedeLoguearseMas() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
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

	// Mismo @PasswordSegura que /auth/register aplica al alta por ADMINISTRADOR — solo letras rechaza
	// con 400, con el error asociado al campo "password".
	@Test
	void crearUsuarioConPasswordSoloLetrasDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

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

	// q matchea por nombre, parcial.
	@Test
	void buscarPorQMatcheaNombre() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString();
		crearUsuarioPlano("Buscable-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		mockMvc.perform(get("/api/v1/usuarios?q=" + marcador).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value(containsString(marcador)));
	}

	// q matchea por email, parcial — sin que el nombre tenga nada que ver con el marcador buscado.
	@Test
	void buscarPorQMatcheaEmail() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString().replace("-", "");
		String email = marcador + "@ucb.edu.bo";
		crearUsuarioPlano("Nombre sin relación", email, true);

		mockMvc.perform(get("/api/v1/usuarios?q=" + marcador).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].email").value(email));
	}

	// q no distingue mayúsculas: se guarda en mayúsculas, se busca en minúsculas.
	@Test
	void busquedaPorQEsCaseInsensitive() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString().toUpperCase();
		String nombre = "MAYUSCULA-" + marcador;
		crearUsuarioPlano(nombre, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		mockMvc.perform(get("/api/v1/usuarios?q=" + ("mayuscula-" + marcador).toLowerCase())
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value(nombre));
	}

	// q ausente y q en blanco (espacios) deben dar exactamente el mismo total — un usuario que borra
	// lo que escribió en el buscador espera volver a ver la lista completa, no una lista vacía.
	@Test
	void qEnBlancoNoFiltra() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		String sinFiltro = mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long totalSinFiltro = ((Number) JsonPath.read(sinFiltro, "$.page.totalElements")).longValue();

		String conQEnBlanco = mockMvc.perform(get("/api/v1/usuarios")
						.param("q", "   ")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long totalConQEnBlanco = ((Number) JsonPath.read(conQEnBlanco, "$.page.totalElements")).longValue();

		assertThat(totalConQEnBlanco).isEqualTo(totalSinFiltro);
	}

	// activo=false trae solo inactivos — combinado con q para aislar del resto de usuarios ya presentes
	// en la base compartida entre clases de test.
	@Test
	void activoFalseTraeSoloInactivos() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString();
		crearUsuarioPlano("Activo-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);
		crearUsuarioPlano("Inactivo-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", false);

		mockMvc.perform(get("/api/v1/usuarios?q=" + marcador + "&activo=false")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("Inactivo-" + marcador))
				.andExpect(jsonPath("$.content[0].activo").value(false));
	}

	// q y activo combinan: con ambos presentes, solo matchea quien cumple los dos a la vez, no la unión.
	@Test
	void qYActivoCombinan() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString();
		crearUsuarioPlano("ComboActivo-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);
		crearUsuarioPlano("ComboInactivo-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", false);

		mockMvc.perform(get("/api/v1/usuarios?q=" + marcador + "&activo=true")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("ComboActivo-" + marcador));
	}

	// El filtro tiene que ir en la consulta, no recortarse en memoria después de paginar: con size=1 y
	// 3 usuarios que matchean el marcador, la página trae 1 elemento pero totalElements/totalPages
	// reflejan las 3 coincidencias reales — no 1 (el tamaño de la página) ni el total de toda la tabla.
	@Test
	void totalElementsReflejaElTotalFiltradoNoElTotalDeLaTabla() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String marcador = UUID.randomUUID().toString();
		crearUsuarioPlano("Filtrado1-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);
		crearUsuarioPlano("Filtrado2-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);
		crearUsuarioPlano("Filtrado3-" + marcador, "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		mockMvc.perform(get("/api/v1/usuarios?q=" + marcador + "&size=1").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(3));
	}

	private String actualizarJson(String nombre, String email, RolSistema rol, boolean activo) {
		return """
				{"nombre":"%s","email":"%s","rolSistema":"%s","activo":%b}"""
				.formatted(nombre, email, rol, activo);
	}

	// El sistema opera con un único ADMINISTRADOR — desactivarse a uno mismo vía DELETE dejaría al
	// sistema sin nadie que pueda administrarlo. 409, no 204.
	@Test
	void unAdministradorNoPuedeDesactivarseAsiMismo() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(delete("/api/v1/usuarios/" + admin.id()).header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Auto-bloqueo"));

		// la cuenta sigue activa: el login sigue funcionando
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(usuarioRepository.findById(admin.id()).orElseThrow().getEmail(), PASSWORD)))
				.andExpect(status().isOk());
	}

	// Mismo motivo, vía PUT con activo:false sobre la propia cuenta.
	@Test
	void unAdministradorNoPuedeDesactivarseAsiMismoViaPut() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		Usuario usuario = usuarioRepository.findById(admin.id()).orElseThrow();

		mockMvc.perform(put("/api/v1/usuarios/" + admin.id())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(actualizarJson(usuario.getNombre(), usuario.getEmail(), RolSistema.ADMINISTRADOR, false)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Auto-bloqueo"));
	}

	// Mismo efecto práctico que desactivarse: quitarse el rol de ADMINISTRADOR a uno mismo.
	@Test
	void unAdministradorNoPuedeQuitarseElRolAsiMismo() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		Usuario usuario = usuarioRepository.findById(admin.id()).orElseThrow();

		mockMvc.perform(put("/api/v1/usuarios/" + admin.id())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(actualizarJson(usuario.getNombre(), usuario.getEmail(), RolSistema.USUARIO, true)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Auto-bloqueo"));
	}

	// El guard es específicamente sobre uno mismo — un ADMINISTRADOR sí puede desactivar, degradar o
	// eliminar a OTRO usuario (incluido otro ADMINISTRADOR) sin problema. No romper el caso normal.
	@Test
	void unAdministradorSiPuedeDesactivarYDegradarAOtroUsuario() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		UsuarioIdYToken otroAdmin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		Usuario otro = usuarioRepository.findById(otroAdmin.id()).orElseThrow();

		mockMvc.perform(put("/api/v1/usuarios/" + otroAdmin.id())
						.header("Authorization", "Bearer " + admin.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(actualizarJson(otro.getNombre(), otro.getEmail(), RolSistema.USUARIO, true)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rolSistema").value("USUARIO"));

		UsuarioIdYToken unTercero = crearUsuarioYObtenerIdYToken(RolSistema.USUARIO);
		mockMvc.perform(delete("/api/v1/usuarios/" + unTercero.id()).header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isNoContent());
	}

	// --- Restablecer la contraseña de otro usuario ---------------------------------------------

	/** Devuelve la contraseña generada, en claro. Es el único endpoint de la API que hace eso. */
	private String resetear(Long id, String tokenAdmin) throws Exception {
		String body = mockMvc.perform(post("/api/v1/usuarios/" + id + "/resetear-password")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.password");
	}

	// Lo que el endpoint promete: la persona vuelve a poder entrar. Se comprueba usando la contraseña
	// devuelta contra el login real, no mirando la base — es lo que va a hacer el usuario.
	@Test
	void resetearPasswordDevuelveUnaContrasenaQueSirveParaIniciarSesion() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuarioPlano("Olvidadizo", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		String passwordNueva = resetear(afectado.getId(), tokenAdmin);

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(afectado.getEmail(), passwordNueva)))
				.andExpect(status().isOk());
	}

	// La contraseña vieja tiene que dejar de servir en el acto: si no, restablecerla no resolvería el
	// caso en el que alguien más la conocía.
	@Test
	void resetearPasswordInutilizaLaContrasenaAnterior() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuarioPlano("Con clave vieja", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		resetear(afectado.getId(), tokenAdmin);

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(afectado.getEmail(), PASSWORD)))
				.andExpect(status().isUnauthorized());
	}

	// El otro efecto del tokenGeneracion++: una sesión que el afectado ya tenía abierta muere al
	// instante, sin esperar a que venza el token. Es la mitad que un cambio de contraseña no cubre
	// por sí solo, y la que importa si se sospecha que la sesión está en manos de otro.
	@Test
	void resetearPasswordCierraLasSesionesQueElAfectadoYaTeniaAbiertas() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		UsuarioIdYToken afectado = crearUsuarioYObtenerIdYToken(RolSistema.USUARIO);

		// La sesión funciona antes del reset.
		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + afectado.token()))
				.andExpect(status().isOk());

		resetear(afectado.id(), tokenAdmin);

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + afectado.token()))
				.andExpect(status().isUnauthorized());
	}

	// El flag viaja en UsuarioResponse, que es de donde lo lee el frontend para mandar a la pantalla
	// de definir contraseña.
	@Test
	void resetearPasswordDejaLaCuentaMarcadaComoTemporal() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuarioPlano("Marcado", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		resetear(afectado.getId(), tokenAdmin);

		mockMvc.perform(get("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("q", afectado.getEmail()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].passwordTemporal").value(true));
	}

	/**
	 * El test que más importa de este bloque: la bitácora registra QUE se restableció la contraseña,
	 * nunca CUÁL. Si esa contraseña llegara a la tabla auditoria_log, quedaría en claro y para siempre
	 * una credencial de otra persona — que es exactamente lo contrario de lo que el registro existe
	 * para lograr. La lista blanca de UsuarioService.detalle es lo que lo evita; esto lo fija.
	 */
	@Test
	void laContrasenaGeneradaNoQuedaEnLaBitacora() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuarioPlano("Auditado", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		String passwordGenerada = resetear(afectado.getId(), tokenAdmin);

		List<AuditoriaLog> registros = auditoriaLogRepository.findByAccion("USUARIO_PASSWORD_RESETEADO");
		assertThat(registros).isNotEmpty();
		assertThat(registros).noneMatch(registro -> registro.getDetalle().contains(passwordGenerada));
		// Y la fila del afectado sí está, con su correo: el registro sirve para algo.
		assertThat(registros).anyMatch(registro -> registro.getDetalle().contains(afectado.getEmail()));
	}

	/**
	 * El afectado se entera. Es el único caso del módulo en que se le notifica algo a la persona sobre
	 * la que se actúa, y tiene un motivo concreto: es quien puede darse cuenta de que nunca pidió ese
	 * restablecimiento.
	 *
	 * <p>Se lee por el repositorio y no por GET /notificaciones porque, después del reset, ese usuario
	 * recibe 403 en todo salvo su perfil — que es justamente lo que comprueba AuthControllerTest.
	 *
	 * <p><b>Y ese 403 es lo que fija la redacción del mensaje</b>, no un detalle aparte: este aviso es
	 * imposible de leer antes de haber definido la contraseña nueva (la bandeja está bloqueada, y la
	 * pantalla que sí se ve no tiene campana). Para cuando alguien lo lee, ya la definió. Por eso no
	 * puede pedirle que la defina: sonaría a que quedó algo pendiente cuando no quedó nada.
	 */
	@Test
	void resetearPasswordNotificaAlUsuarioAfectado() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuarioPlano("Avisado", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		String passwordGenerada = resetear(afectado.getId(), tokenAdmin);

		List<Notificacion> suyas = notificacionRepository
				.findByUsuarioIdOrderByCreadoEnDesc(afectado.getId(), PageRequest.of(0, 10))
				.getContent();
		assertThat(suyas).isNotEmpty();
		String mensaje = suyas.getFirst().getMensaje();
		assertThat(mensaje).contains("restableció tu contraseña");
		// Lo que el aviso SÍ tiene que dar es la salida ante un restablecimiento que nadie pidió.
		assertThat(mensaje).contains("Si no lo pediste");
		// Y lo que NO puede hacer es mandar a definir una contraseña que ya está definida.
		assertThat(mensaje).doesNotContain("tendrás que").doesNotContain("próxima vez");
		// Ni siquiera acá viaja la contraseña: el aviso avisa, no entrega.
		assertThat(mensaje).doesNotContain(passwordGenerada);
	}

	// Mismo criterio que suspender a un administrador: restablecerle la contraseña a un par es poder
	// tomar su cuenta, así que el resto se entera. Sin esto sería la forma silenciosa de hacerlo.
	@Test
	void resetearPasswordAUnAdministradorAvisaALosDemasAdministradores() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		UsuarioIdYToken testigo = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);
		UsuarioIdYToken afectado = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);

		resetear(afectado.id(), admin.token());

		List<Notificacion> delTestigo = notificacionRepository
				.findByUsuarioIdOrderByCreadoEnDesc(testigo.id(), PageRequest.of(0, 10))
				.getContent();
		assertThat(delTestigo).isNotEmpty();
		assertThat(delTestigo.getFirst().getMensaje()).contains("restableció la contraseña del administrador");
	}

	// Sobre la propia cuenta no: la acción mataría la sesión de quien la pide en el mismo request que
	// le devuelve la contraseña. Para eso está /auth/cambiar-password, que reautentica.
	@Test
	void unAdministradorNoPuedeResetearSuPropiaContrasena() throws Exception {
		UsuarioIdYToken admin = crearUsuarioYObtenerIdYToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(post("/api/v1/usuarios/" + admin.id() + "/resetear-password")
						.header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Auto-bloqueo"))
				.andExpect(jsonPath("$.detail").value(containsString("desde tu perfil")));

		// Y su sesión sigue viva: el guard corta antes de tocar nada.
		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + admin.token()))
				.andExpect(status().isOk());
	}

	// El endpoint cuelga de /usuarios/**, que SecurityConfig ya restringe a ADMINISTRADOR. Se verifica
	// igual: es la puerta por la que se podría tomar cualquier cuenta del sistema.
	@Test
	void resetearPasswordComoUsuarioNormalDevuelve403() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.USUARIO);
		Usuario otro = crearUsuarioPlano("Ajeno", "test-" + UUID.randomUUID() + "@ucb.edu.bo", true);

		mockMvc.perform(post("/api/v1/usuarios/" + otro.getId() + "/resetear-password")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void resetearPasswordDeUnUsuarioInexistenteDevuelve404() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(post("/api/v1/usuarios/999999999/resetear-password")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNotFound());
	}
}
