package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
// Estas pruebas crean cuentas con /auth/register, que desde el 2026-11-29 está apagado por defecto (ver
// RegistroSoloConGoogleTest): acá se enciende.
@SpringBootTest(properties = "sad-ucb.registro.con-password=true")
@AutoConfigureMockMvc
class AuthControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private String emailUnico() {
		return "test-" + UUID.randomUUID() + "@ucb.edu.bo";
	}

	private String registrarJson(String nombre, String email, String password) {
		return """
				{"nombre":"%s","email":"%s","password":"%s"}""".formatted(nombre, email, password);
	}

	private String loginJson(String email, String password) {
		return """
				{"email":"%s","password":"%s"}""".formatted(email, password);
	}

	private String registrarYLoguear(String email) throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", email, PASSWORD)))
				.andExpect(status().isCreated());

		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	// Registro exitoso devuelve el usuario creado; login inmediato con esas credenciales devuelve access + refresh token.
	@Test
	void registroYLoginExitoso() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Ana Pérez", email, PASSWORD)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.rolSistema").value("USUARIO"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty());
	}

	// Solo correos institucionales crean cuenta (sad-ucb.registro.dominios-permitidos, por defecto ucb.edu.bo; pedido
	// del 2026-10-16): ni otro dominio ni un subdominio. Una cuenta de otro dominio que ya existe entra igual.
	@Test
	void registroSoloConCorreoInstitucional() throws Exception {
		for (String email : List.of("ana" + UUID.randomUUID() + "@gmail.com", "ana" + UUID.randomUUID() + "@est.ucb.edu.bo")) {
			mockMvc.perform(post("/api/v1/auth/register")
							.contentType(MediaType.APPLICATION_JSON)
							.content(registrarJson("Ana Pérez", email, PASSWORD)))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.title").value("Correo no admitido"))
					.andExpect(jsonPath("$.detail").value("Para crear una cuenta usa tu correo institucional (@ucb.edu.bo)."));
			assertThat(usuarioRepository.findByEmail(email)).isEmpty();
		}

		String externo = "externo" + UUID.randomUUID() + "@gmail.com";
		Usuario cuenta = new Usuario();
		cuenta.setNombre("Docente externo");
		cuenta.setEmail(externo);
		cuenta.setPasswordHash(passwordEncoder.encode(PASSWORD));
		cuenta.setRolSistema(RolSistema.USUARIO);
		cuenta.setActivo(true);
		usuarioRepository.save(cuenta);
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(externo, PASSWORD)))
				.andExpect(status().isOk());
	}

	// Password incorrecta en el login rechaza con 401, sin filtrar si el email existe o no.
	@Test
	void loginConPasswordIncorrectaDevuelve401() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registrarJson("Ana Pérez", email, PASSWORD)));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, "clave-incorrecta")))
				.andExpect(status().isUnauthorized());
	}

	// El email se guarda sin espacios y en minúsculas, y el login lo encuentra aunque se escriba con otra
	// capitalización que la del registro.
	@Test
	void registroNormalizaElEmailYElLoginNoDistingueMayusculas() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Ana Pérez", "  " + email.toUpperCase() + " ", PASSWORD)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(email));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson("Test" + email.substring("test".length()), PASSWORD)))
				.andExpect(status().isOk());
	}

	// Un email que ya tiene cuenta, escrito con otra capitalización, sigue siendo el mismo: 409 y no se crea otra.
	@Test
	void registroConUnEmailExistenteEnOtraCapitalizacionDevuelve409() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Ana Pérez", email, PASSWORD)))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Otra Ana", email.toUpperCase(), PASSWORD)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Email duplicado"));

		assertThat(usuarioRepository.findByEmail(email)).get().extracting(Usuario::getNombre).isEqualTo("Ana Pérez");
	}

	// Red de la base (V18): si el existsByEmail del servicio no ve la otra cuenta —lo que pasa con dos registros
	// simultáneos—, el índice único sobre lower(email) la rechaza igual, y la respuesta es el mismo 409, no un 500.
	// Para provocarlo sin depender del timing, la fila existente se inserta por SQL con mayúsculas: así el
	// existsByEmail, que compara el texto exacto, no la encuentra.
	@Test
	void indiceUnicoSobreElEmailEnMinusculasDevuelve409() throws Exception {
		String email = emailUnico();
		jdbcTemplate.update("INSERT INTO usuario (nombre, email, password_hash) VALUES (?, ?, ?)",
				"Insertado por SQL", email.toUpperCase(), passwordEncoder.encode(PASSWORD));

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Ana Pérez", email, PASSWORD)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Email duplicado"));
	}

	// /auth/me sin header Authorization rechaza con 401 (ruta protegida por el filtro JWT, no por @PreAuthorize).
	@Test
	void meSinTokenDevuelve401() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
	}

	// Con un access token válido, /auth/me devuelve el perfil del usuario autenticado.
	@Test
	void meConTokenValidoDevuelvePerfil() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	// Logout revoca el access token (queda en token_revocado); usarlo después de logout debe rechazar con 401.
	@Test
	void logoutRevocaElAccessToken() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isUnauthorized());
	}

	// --- Que cerrar sesión cierre la sesión -----------------------------------------------------

	/** Inicia sesión y devuelve el par entero, que es lo que hace falta para mirar el refresh. */
	private String[] loguearYObtenerPar(String email) throws Exception {
		String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return new String[] {JsonPath.read(cuerpo, "$.accessToken"), JsonPath.read(cuerpo, "$.refreshToken")};
	}

	private void cerrarSesion(String accessToken) throws Exception {
		mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isNoContent());
	}

	private org.springframework.test.web.servlet.ResultActions refrescar(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"refreshToken":"%s"}""".formatted(refreshToken)));
	}

	/**
	 * <b>El test que faltaba.</b> Hasta el 2026-09-21 el logout revocaba solo el access token, así
	 * que el refresh seguía canjeable durante sus siete días de vida: cerrar sesión no cerraba nada,
	 * alcanzaba un /refresh para volver a entrar.
	 *
	 * <p>Sobrevivió tanto porque {@code logoutRevocaElAccessToken} comprueba justo la mitad que sí
	 * funcionaba. Es un buen recordatorio de que un test verde solo cubre lo que mira.
	 */
	@Test
	void logoutRevocaTambienElRefreshToken() throws Exception {
		String email = emailUnico();
		registrarYLoguear(email);
		String[] par = loguearYObtenerPar(email);

		cerrarSesion(par[0]);

		refrescar(par[1]).andExpect(status().isUnauthorized());
	}

	/**
	 * La otra mitad, y la que impide "arreglarlo" incrementando {@code tokenGeneracion}: eso cerraría
	 * las sesiones de todos los dispositivos de esa persona. Cerrar sesión en el navegador de la
	 * universidad no puede echarte del teléfono.
	 */
	@Test
	void logoutNoAfectaLaSesionDeOtroDispositivo() throws Exception {
		String email = emailUnico();
		registrarYLoguear(email);
		String[] telefono = loguearYObtenerPar(email);
		String[] laptop = loguearYObtenerPar(email);

		cerrarSesion(laptop[0]);

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + telefono[0]))
				.andExpect(status().isOk());
		refrescar(telefono[1]).andExpect(status().isOk());
	}

	/**
	 * Caso borde del {@code UNIQUE} de {@code token_revocado}: si alguien renovó la sesión y después
	 * cierra sesión con el access token <b>viejo</b> (que todavía no venció), el refresh enlazado a
	 * ese access ya se revocó al rotar. Insertarlo de nuevo sería una violación de constraint, o sea
	 * un 500 justo al cerrar sesión.
	 */
	@Test
	void logoutDespuesDeRotarElRefreshNoRevienta() throws Exception {
		String email = emailUnico();
		registrarYLoguear(email);
		String[] par = loguearYObtenerPar(email);

		refrescar(par[1]).andExpect(status().isOk());

		cerrarSesion(par[0]);
	}

	// Cada /refresh emite un refresh token nuevo distinto del anterior (rotación); reusar el viejo ya consumido rechaza con 401.
	@Test
	void refreshRotaElTokenYRechazaReuso() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(registrarJson("Ana Pérez", email, PASSWORD)));
		String loginBody = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String refreshToken = JsonPath.read(loginBody, "$.refreshToken");

		String refreshJson = """
				{"refreshToken":"%s"}""".formatted(refreshToken);

		String refreshedBody = mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(refreshJson))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String nuevoRefreshToken = JsonPath.read(refreshedBody, "$.refreshToken");
		assertThat(nuevoRefreshToken).isNotEqualTo(refreshToken);

		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content(refreshJson))
				.andExpect(status().isUnauthorized());
	}

	// @PasswordSegura exige letra + número además del largo — solo letras rechaza con 400, y el error
	// queda asociado al campo "password" (no como mensaje global), como espera el frontend.
	@Test
	void registroConPasswordSoloLetrasDevuelve400() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), "abcdefgh")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("password:")));
	}

	// Mismo criterio, solo números.
	@Test
	void registroConPasswordSoloNumerosDevuelve400() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), "12345678")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("password:")));
	}

	// 7 caracteres (uno menos que el mínimo) rechaza con 400, aunque tenga letra y número.
	@Test
	void registroConPasswordDe7CaracteresDevuelve400() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), "abc1234")))
				.andExpect(status().isBadRequest());
	}

	// Los bordes exactos (8 y 72 caracteres) se aceptan — el error clásico de off-by-one sería
	// rechazar el límite en vez de solo lo que está estrictamente fuera de rango. El máximo es 72,
	// no 100: es el límite real de BCryptPasswordEncoder (ver PasswordSeguraValidator).
	@Test
	void registroConPasswordDeExactamente8Y72CaracteresDevuelve201() throws Exception {
		String password8 = "abcdefg1"; // 8 caracteres exactos
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), password8)))
				.andExpect(status().isCreated());

		String password72 = "a1".repeat(36); // 72 caracteres exactos, letra+número
		assertThat(password72).hasSize(72);
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), password72)))
				.andExpect(status().isCreated());
	}

	// El límite real de bcrypt es 72 BYTES UTF-8, no 72 caracteres. 71 "á" + 1 dígito son 72
	// caracteres (pasarían un chequeo por length()) pero 143 bytes en UTF-8 — tienen que rechazar con
	// 400 antes de llegar al encoder, no reventar con un 500 (IllegalArgumentException de bcrypt).
	@Test
	void registroConPasswordDe72CaracteresPeroMasDe72BytesUtf8Devuelve400() throws Exception {
		String passwordAcentuada = "á".repeat(71) + "1";
		assertThat(passwordAcentuada).hasSize(72);
		assertThat(passwordAcentuada.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).isEqualTo(143);

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Usuario de Prueba", emailUnico(), passwordAcentuada)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("password:")));
	}

	// La regla nueva rige solo donde se fija una contraseña (registro, alta por ADMINISTRADOR); el login
	// nunca la valida, porque ya existen cuentas creadas antes de esta regla y ese hash sigue siendo
	// válido en la base. Se crea el usuario directo por repositorio (sin pasar por el DTO de registro)
	// con una contraseña que hoy no cumpliría @PasswordSegura, y el login igual funciona.
	@Test
	void loginConPasswordQueNoCumpleLaReglaNuevaSigueFuncionando() throws Exception {
		String passwordVieja = "abcdefgh"; // solo letras, no pasaría @PasswordSegura hoy
		String email = emailUnico();
		Usuario usuario = new Usuario();
		usuario.setNombre("Cuenta anterior a la regla");
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(passwordVieja));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, passwordVieja)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty());
	}

	private String cambiarPasswordJson(String actual, String nueva) {
		return """
				{"passwordActual":"%s","passwordNueva":"%s"}""".formatted(actual, nueva);
	}

	// Cambio correcto -> 204, la nueva sirve para loguearse, y el access token emitido antes del cambio
	// deja de servir: cambiar la contraseña invalida las sesiones abiertas (ver tokensValidosDesde en
	// Usuario), que es justo lo que se busca si alguien la cambia porque sospecha que se la robaron.
	@Test
	void cambiarPasswordExitosoPermiteLoguearseConLaNuevaEInvalidaElAccessTokenViejo() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);
		String nuevaPassword = "clave67890";

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson(PASSWORD, nuevaPassword)))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, nuevaPassword)))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isUnauthorized());
	}

	// passwordActual equivocada -> 401 (distinguible por status del 400 de un formato invalido), y la
	// contraseña no cambia: el login con la vieja sigue funcionando.
	@Test
	void cambiarPasswordConActualIncorrectaDevuelve401YNoCambiaNada() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson("clave-incorrecta", "clave67890")))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk());
	}

	// La nueva contraseña pasa por la misma regla @PasswordSegura del registro.
	@Test
	void cambiarPasswordConNuevaQueNoCumpleLaPoliticaDevuelve400() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson(PASSWORD, "abcdefgh")))
				.andExpect(status().isBadRequest());
	}

	// Cambiarla por la misma contraseña no es un cambio -> 400.
	@Test
	void cambiarPasswordConNuevaIgualALaActualDevuelve400() throws Exception {
		String email = emailUnico();
		String accessToken = registrarYLoguear(email);

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson(PASSWORD, PASSWORD)))
				.andExpect(status().isBadRequest());
	}

	// Sin token no hay cuenta sobre la cual operar -> 401.
	@Test
	void cambiarPasswordSinTokenDevuelve401() throws Exception {
		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson("x", "clave67890")))
				.andExpect(status().isUnauthorized());
	}

	// --- El candado de la contraseña temporal ---------------------------------------------------

	/**
	 * Deja una cuenta en el mismo estado en que la deja un restablecimiento hecho por un
	 * administrador, y devuelve un access token suyo.
	 *
	 * <p>Se marca la fila directo en vez de llamar a POST /usuarios/{id}/resetear-password: acá se
	 * está probando el filtro, no el endpoint que pone la marca (eso es cosa de UsuarioControllerTest).
	 * Mezclarlos haría que un fallo en cualquiera de los dos rompiera los dos grupos de tests.
	 */
	private String loguearConPasswordTemporal() throws Exception {
		String email = emailUnico();
		String token = registrarYLoguear(email);
		Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
		usuario.setPasswordTemporal(true);
		usuarioRepository.save(usuario);
		return token;
	}

	/**
	 * El corazón del asunto: con contraseña temporal se puede iniciar sesión, pero no usar el sistema.
	 * Sin esto, "el usuario está obligado a definir una contraseña propia" sería una promesa del
	 * frontend, y bastaría llamar la API directo para no cumplirla.
	 */
	@Test
	void conPasswordTemporalNoSePuedeUsarElRestoDeLaApi() throws Exception {
		String token = loguearConPasswordTemporal();

		mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.title").value("Contraseña temporal"));
	}

	/**
	 * El 403 tiene que ser distinguible de un 403 de permisos, y por eso se comprueba el title.
	 * Del lado del frontend un 403 cualquiera cuenta como "sesión rechazada" y termina cerrando la
	 * sesión: con el title genérico, el candado expulsaría al usuario en vez de encerrarlo.
	 */
	@Test
	void elCandadoDejaPasarSoloElPerfilElCambioDePasswordYElCierreDeSesion() throws Exception {
		String token = loguearConPasswordTemporal();

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.passwordTemporal").value(true));

		mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	// El rol no le gana al candado: un ADMINISTRADOR con contraseña temporal tampoco administra nada.
	@Test
	void conPasswordTemporalUnAdministradorTampocoPuedeGestionarUsuarios() throws Exception {
		String email = emailUnico();
		String token = registrarYLoguear(email);
		Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
		usuario.setRolSistema(RolSistema.ADMINISTRADOR);
		usuario.setPasswordTemporal(true);
		usuarioRepository.save(usuario);

		mockMvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.title").value("Contraseña temporal"));
	}

	/**
	 * La salida del candado, que es el único camino que hay. Después de definir una contraseña propia
	 * la cuenta vuelve a funcionar normal — y hay que volver a loguearse, porque cambiar la contraseña
	 * invalida el token anterior (eso es de antes, no de esta funcionalidad).
	 */
	@Test
	void definirUnaPasswordPropiaLevantaElCandado() throws Exception {
		String email = emailUnico();
		String token = registrarYLoguear(email);
		Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
		usuario.setPasswordTemporal(true);
		usuarioRepository.save(usuario);

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(cambiarPasswordJson(PASSWORD, "propia67890")))
				.andExpect(status().isNoContent());

		String tokenNuevo = JsonPath.read(
				mockMvc.perform(post("/api/v1/auth/login")
								.contentType(MediaType.APPLICATION_JSON)
								.content(loginJson(email, "propia67890")))
						.andExpect(status().isOk())
						.andReturn()
						.getResponse()
						.getContentAsString(),
				"$.accessToken");

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + tokenNuevo))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.passwordTemporal").value(false));
		mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + tokenNuevo))
				.andExpect(status().isOk());
	}

	// El filtro solo mira peticiones ya autenticadas: los endpoints públicos siguen funcionando igual,
	// y un preflight OPTIONS (que no lleva Authorization) tampoco lo despierta.
	@Test
	void elCandadoNoAfectaALasPeticionesSinAutenticacion() throws Exception {
		String email = emailUnico();
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(registrarJson("Sin candado", email, PASSWORD)))
				.andExpect(status().isCreated());
		Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
		usuario.setPasswordTemporal(true);
		usuarioRepository.save(usuario);

		// Loguearse tiene que seguir siendo posible: es como se llega a definir la contraseña.
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson(email, PASSWORD)))
				.andExpect(status().isOk());
	}

	// Sin sad-ucb.google.client-id (como en estos tests), el login con Google responde 503 y el resto sigue igual.
	@Test
	void sinClientIdElLoginConGoogleNoEstaDisponible() throws Exception {
		mockMvc.perform(post("/api/v1/auth/google")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"credential\":\"cualquier-cosa\"}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("Google no disponible"));
	}
}
