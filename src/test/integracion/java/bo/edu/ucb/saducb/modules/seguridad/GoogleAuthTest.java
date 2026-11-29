package bo.edu.ucb.saducb.modules.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Iniciar sesión con Google (V40). Los ID tokens los firma {@link GoogleFalso} con una clave propia que publica como
 * lo hace Google, así que pasan por la verificación real.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class GoogleAuthTest {

	private static final String PASSWORD = "clave12345";
	private static final GoogleFalso GOOGLE = GoogleFalso.iniciar();

	@DynamicPropertySource
	static void apuntarAGoogleFalso(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.google.client-id", () -> GoogleFalso.CLIENT_ID);
		registro.add("sad-ucb.google.jwks-uri", GOOGLE::jwksUri);
		// Gmail se admite acá para probar las cuentas personales (sin «hd»); por defecto solo entra ucb.edu.bo.
		registro.add("sad-ucb.registro.dominios-permitidos", () -> "ucb.edu.bo, gmail.com");
	}

	@AfterAll
	static void detenerGoogleFalso() {
		GOOGLE.detener();
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private static String sub() {
		return "google-" + UUID.randomUUID();
	}

	private static String email(String dominio) {
		return "g-" + UUID.randomUUID() + "@" + dominio;
	}

	private ResultActions entrarConGoogle(String idToken) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/google")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"credential\":\"%s\"}".formatted(idToken)));
	}

	private ResultActions registrarConGoogle(String idToken, String nombre) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/google/registro")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"credential\":\"%s\",\"nombre\":\"%s\"}".formatted(idToken, nombre)));
	}

	private Usuario cuentaConPassword(String email) {
		Usuario u = new Usuario();
		u.setNombre("Con Contraseña");
		u.setEmail(email);
		u.setPasswordHash(passwordEncoder.encode(PASSWORD));
		u.setRolSistema(RolSistema.USUARIO);
		u.setActivo(true);
		return usuarioRepository.save(u);
	}

	private String accessToken(ResultActions respuesta) throws Exception {
		return JsonPath.read(respuesta.andReturn().getResponse().getContentAsString(), "$.accessToken");
	}

	// Sin cuenta: no se crea nada todavía. El 404 trae el correo y el nombre para preguntar antes.
	@Test
	void sinCuentaRespondeCuentaNoRegistradaConCorreoYNombre() throws Exception {
		String email = email("gmail.com");

		entrarConGoogle(GOOGLE.idToken(sub(), email, Map.of("name", "Ana Pérez")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.title").value("Cuenta no registrada"))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.nombre").value("Ana Pérez"));

		assertThat(usuarioRepository.findByEmail(email)).isEmpty();
	}

	// Confirmar crea la cuenta sin contraseña, con el nombre elegido, y deja la sesión iniciada. La próxima vez entra
	// directo por la misma cuenta de Google.
	@Test
	void registroConGoogleCreaLaCuentaYLaProximaVezEntraDirecto() throws Exception {
		String sub = sub();
		String email = email("gmail.com");

		String token = accessToken(registrarConGoogle(GOOGLE.idToken(sub, email), "Ana Editada")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.refreshToken").isNotEmpty()));

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Ana Editada"))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.rolSistema").value("USUARIO"))
				.andExpect(jsonPath("$.tienePassword").value(false))
				.andExpect(jsonPath("$.vinculadoConGoogle").value(true));

		entrarConGoogle(GOOGLE.idToken(sub, email)).andExpect(status().isOk());
	}

	// Crear la cuenta con Google también exige un dominio admitido (sad-ucb.registro.dominios-permitidos, 2026-10-16).
	@Test
	void registroConGoogleDeUnDominioNoAdmitidoNoCreaLaCuenta() throws Exception {
		String email = email("hotmail.com");

		registrarConGoogle(GOOGLE.idToken(sub(), email), "Ana")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Correo no admitido"))
				.andExpect(jsonPath("$.detail").value(
						"Para crear una cuenta usa tu correo institucional (@ucb.edu.bo o @gmail.com)."));

		assertThat(usuarioRepository.findByEmail(email)).isEmpty();
	}

	// Doble clic en "Crear mi cuenta", u otra pestaña: la segunda vez entra a la cuenta que ya hay.
	@Test
	void registrarDosVecesEntraALaMismaCuenta() throws Exception {
		String sub = sub();
		String email = email("gmail.com");

		registrarConGoogle(GOOGLE.idToken(sub, email), "Ana").andExpect(status().isCreated());
		registrarConGoogle(GOOGLE.idToken(sub, email), "Ana").andExpect(status().isCreated());

		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM usuario WHERE email = ?", Integer.class, email))
				.isEqualTo(1);
	}

	// Sin nombre (o en blanco) se usa el de Google.
	@Test
	void registroSinNombreUsaElDeGoogle() throws Exception {
		String email = email("gmail.com");

		registrarConGoogle(GOOGLE.idToken(sub(), email, Map.of("name", "Nombre de Google")), " ")
				.andExpect(status().isCreated());

		assertThat(usuarioRepository.findByEmail(email).orElseThrow().getNombre()).isEqualTo("Nombre de Google");
	}

	// Una cuenta con contraseña y correo de Gmail se vincula sola y queda en la bitácora. Desde la revisión del 2026-11-29
	// la contraseña **deja de valer** y se cierran sus sesiones: no hay forma de saber quién la puso (antes cualquiera
	// registraba un correo ajeno con su contraseña, y al entrar el dueño con Google quedaba dentro de la cuenta del otro,
	// que seguía entrando). El dueño puede definir una nueva desde su perfil, confirmando con Google.
	@Test
	void cuentaConPasswordAlVincularseConGooglePierdeLaContrasenaYSusSesiones() throws Exception {
		String email = email("gmail.com");
		Usuario existente = cuentaConPassword(email);
		String sub = sub();
		String sesionAnterior = accessToken(mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk()));

		String sesionGoogle = accessToken(entrarConGoogle(GOOGLE.idToken(sub, email)).andExpect(status().isOk()));

		Usuario vinculado = usuarioRepository.findById(existente.getId()).orElseThrow();
		assertThat(vinculado.getGoogleSub()).isEqualTo(sub);
		assertThat(vinculado.getPasswordHash()).isNull();
		assertThat(jdbcTemplate.queryForObject(
						"SELECT count(*) FROM auditoria_log WHERE accion = 'USUARIO_GOOGLE_VINCULADO' AND usuario_id = ?",
						Integer.class,
						existente.getId()))
				.isEqualTo(1);
		// La contraseña ya no entra, y la sesión que se abrió con ella quedó cerrada.
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().is4xxClientError());
		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + sesionAnterior))
				.andExpect(status().isUnauthorized());
		// La sesión que acaba de abrir con Google sí vale.
		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + sesionGoogle))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tienePassword").value(false))
				.andExpect(jsonPath("$.vinculadoConGoogle").value(true));
	}

	// Una cuenta de Google Workspace (trae "hd", como las de la UCB) también es dueña de su correo.
	@Test
	void cuentaDeWorkspaceSeVinculaSola() throws Exception {
		String email = email("ucb.edu.bo");
		cuentaConPassword(email);

		entrarConGoogle(GOOGLE.idToken(sub(), email, Map.of("hd", "ucb.edu.bo"))).andExpect(status().isOk());
	}

	// Con un correo que no es de Google (una cuenta de Google creada con un Hotmail), no se vincula sin la contraseña.
	@Test
	void correoQueNoEsDeGoogleNoSeVinculaSolo() throws Exception {
		String email = email("hotmail.com");
		Usuario existente = cuentaConPassword(email);

		entrarConGoogle(GOOGLE.idToken(sub(), email))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Cuenta existente"));

		assertThat(usuarioRepository.findById(existente.getId()).orElseThrow().getGoogleSub()).isNull();
	}

	// El mismo correo con otra cuenta de Google (la vinculada se borró y se creó otra): no se pisa la vinculación.
	@Test
	void cuentaVinculadaAOtraCuentaDeGoogleNoSePisa() throws Exception {
		String email = email("gmail.com");
		String subOriginal = sub();
		registrarConGoogle(GOOGLE.idToken(subOriginal, email), "Ana").andExpect(status().isCreated());

		entrarConGoogle(GOOGLE.idToken(sub(), email)).andExpect(status().isConflict());

		assertThat(usuarioRepository.findByEmail(email).orElseThrow().getGoogleSub()).isEqualTo(subOriginal);
	}

	// La comprobación que más importa: un token que Google emitió para otra aplicación no sirve acá.
	@Test
	void tokenEmitidoParaOtraAplicacionDevuelve401() throws Exception {
		entrarConGoogle(GOOGLE.idToken(sub(), email("gmail.com"), Map.of("aud", "otra-app.apps.googleusercontent.com")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Credencial de Google inválida"));
	}

	@Test
	void tokenFirmadoConUnaClaveQueGoogleNoPublicoDevuelve401() throws Exception {
		entrarConGoogle(GOOGLE.idTokenFirmadoConOtraClave(sub(), email("gmail.com")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void tokenVencidoDevuelve401() throws Exception {
		Instant hace2Horas = Instant.now().minus(Duration.ofHours(2));
		entrarConGoogle(GOOGLE.idToken(
						sub(), email("gmail.com"), Map.of("iat", hace2Horas, "exp", hace2Horas.plus(Duration.ofHours(1)))))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void emisorQueNoEsGoogleDevuelve401() throws Exception {
		entrarConGoogle(GOOGLE.idToken(sub(), email("gmail.com"), Map.of("iss", "https://otro-proveedor.example")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void correoSinVerificarDevuelve401() throws Exception {
		entrarConGoogle(GOOGLE.idToken(sub(), email("gmail.com"), Map.of("email_verified", false)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void basuraEnLugarDeTokenDevuelve401() throws Exception {
		entrarConGoogle("esto-no-es-un-jwt").andExpect(status().isUnauthorized());
	}

	// Una cuenta desactivada no entra por ningún camino.
	@Test
	void cuentaDesactivadaNoEntraConGoogle() throws Exception {
		String sub = sub();
		String email = email("gmail.com");
		registrarConGoogle(GOOGLE.idToken(sub, email), "Ana").andExpect(status().isCreated());
		Usuario u = usuarioRepository.findByEmail(email).orElseThrow();
		u.setActivo(false);
		usuarioRepository.save(u);

		entrarConGoogle(GOOGLE.idToken(sub, email)).andExpect(status().isUnauthorized());
	}

	// Sin contraseña, el login con contraseña responde igual que con una equivocada.
	@Test
	void cuentaSoloGoogleNoEntraConPassword() throws Exception {
		String email = email("gmail.com");
		registrarConGoogle(GOOGLE.idToken(sub(), email), "Ana").andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));
	}

	// Sin contraseña no hay nada que cambiar; se define confirmando con Google, y después entra con las dos.
	@Test
	void cuentaSoloGoogleDefineSuPasswordConfirmandoConGoogle() throws Exception {
		String sub = sub();
		String email = email("gmail.com");
		String token = accessToken(registrarConGoogle(GOOGLE.idToken(sub, email), "Ana"));

		mockMvc.perform(post("/api/v1/auth/cambiar-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"passwordActual\":\"loquesea1\",\"passwordNueva\":\"nueva12345\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Cuenta sin contraseña"));

		mockMvc.perform(post("/api/v1/auth/definir-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"credential\":\"%s\",\"passwordNueva\":\"nueva12345\"}"
								.formatted(GOOGLE.idToken(sub, email))))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"nueva12345\"}".formatted(email)))
				.andExpect(status().isOk());
		// La sesión sigue: no se cambió ninguna credencial, se agregó una.
		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tienePassword").value(true));

		mockMvc.perform(post("/api/v1/auth/definir-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"credential\":\"%s\",\"passwordNueva\":\"otra123456\"}"
								.formatted(GOOGLE.idToken(sub, email))))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Contraseña ya definida"));
	}

	// Estar logueado no alcanza: la confirmación tiene que ser de la misma cuenta de Google, y reciente.
	@Test
	void definirPasswordExigeLaMismaCuentaDeGoogleYUnaConfirmacionReciente() throws Exception {
		String sub = sub();
		String email = email("gmail.com");
		String token = accessToken(registrarConGoogle(GOOGLE.idToken(sub, email), "Ana"));

		mockMvc.perform(post("/api/v1/auth/definir-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"credential\":\"%s\",\"passwordNueva\":\"nueva12345\"}"
								.formatted(GOOGLE.idToken(sub(), email("gmail.com")))))
				.andExpect(status().isUnauthorized());

		Instant hace20Minutos = Instant.now().minus(Duration.ofMinutes(20));
		mockMvc.perform(post("/api/v1/auth/definir-password")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"credential\":\"%s\",\"passwordNueva\":\"nueva12345\"}"
								.formatted(GOOGLE.idToken(sub, email, Map.of("iat", hace20Minutos)))))
				.andExpect(status().isUnauthorized());

		assertThat(usuarioRepository.findByEmail(email).orElseThrow().getPasswordHash()).isNull();
	}

	// La base, no solo el servicio, impide una cuenta sin ninguna forma de entrar.
	@Test
	void laBaseRechazaUnaCuentaSinPasswordNiGoogle() {
		assertThatThrownBy(() -> jdbcTemplate.update(
						"INSERT INTO usuario (nombre, email, rol_sistema, activo, creado_en, actualizado_en) "
								+ "VALUES ('Nadie', ?, 'USUARIO', true, now(), now())",
						email("gmail.com")))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("chk_usuario_forma_de_entrar");
	}
}
