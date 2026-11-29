package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.audit.AuditoriaService;
import bo.edu.ucb.saducb.common.exception.ContrasenaActualIncorrectaException;
import bo.edu.ucb.saducb.common.exception.CorreoNoAdmitidoException;
import bo.edu.ucb.saducb.common.exception.ContrasenaSinCambiosException;
import bo.edu.ucb.saducb.common.exception.CredencialGoogleInvalidaException;
import bo.edu.ucb.saducb.common.exception.CredencialesInvalidasException;
import bo.edu.ucb.saducb.common.exception.CuentaGoogleEnConflictoException;
import bo.edu.ucb.saducb.common.exception.CuentaGoogleNoRegistradaException;
import bo.edu.ucb.saducb.common.exception.CuentaSinPasswordException;
import bo.edu.ucb.saducb.common.exception.DominioNoPermitidoException;
import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.RegistroSoloConGoogleException;
import bo.edu.ucb.saducb.common.exception.PasswordYaDefinidaException;
import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.seguridad.config.GoogleProperties;
import bo.edu.ucb.saducb.modules.seguridad.config.RegistroProperties;
import bo.edu.ucb.saducb.modules.seguridad.dto.CambiarPasswordRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.DefinirPasswordRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.GoogleRegistroRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.LoginRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.RefreshRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.RegisterRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.TokenResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.TokenRevocado;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.TokenRevocadoRepository;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.JwtService;
import bo.edu.ucb.saducb.security.TipoToken;
import bo.edu.ucb.saducb.security.TokenGenerado;
import io.jsonwebtoken.Claims;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@EnableConfigurationProperties(RegistroProperties.class)
public class AuthService {

	private final UsuarioRepository usuarioRepository;
	private final TokenRevocadoRepository tokenRevocadoRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final AuditoriaService auditoriaService;
	private final VerificadorGoogle verificadorGoogle;
	private final GoogleProperties googleProperties;
	private final RegistroProperties registroProperties;

	/**
	 * Cuánto puede tener el ID token con el que se confirma definir una contraseña. Google los emite por una hora, pero
	 * para esto se pide uno recién sacado: es lo que reemplaza a escribir la contraseña actual.
	 */
	static final Duration CONFIRMACION_GOOGLE_RECIENTE = Duration.ofMinutes(10);

	public AuthService(
			UsuarioRepository usuarioRepository,
			TokenRevocadoRepository tokenRevocadoRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			AuditoriaService auditoriaService,
			VerificadorGoogle verificadorGoogle,
			GoogleProperties googleProperties,
			RegistroProperties registroProperties) {
		this.usuarioRepository = usuarioRepository;
		this.tokenRevocadoRepository = tokenRevocadoRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.auditoriaService = auditoriaService;
		this.verificadorGoogle = verificadorGoogle;
		this.googleProperties = googleProperties;
		this.registroProperties = registroProperties;
	}

	@Transactional
	public UsuarioResponse registrar(RegisterRequest request) {
		if (!registroProperties.conPassword()) {
			throw new RegistroSoloConGoogleException();
		}
		validarCorreoParaRegistro(request.email());
		if (usuarioRepository.existsByEmail(request.email())) {
			throw new EmailYaRegistradoException(request.email());
		}
		Usuario usuario = new Usuario();
		usuario.setNombre(request.nombre());
		usuario.setEmail(request.email());
		usuario.setPasswordHash(passwordEncoder.encode(request.password()));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		return UsuarioResponse.desde(usuarioRepository.save(usuario));
	}

	/**
	 * Una cuenta propia solo con un correo institucional (sad-ucb.registro.dominios-permitidos; pedido del autor del
	 * 2026-10-16). Entrar con una cuenta que ya existe no se limita, y el administrador puede crear cualquiera.
	 */
	private void validarCorreoParaRegistro(String email) {
		if (!registroProperties.admite(email)) {
			throw new CorreoNoAdmitidoException(registroProperties.paraMostrar());
		}
	}

	public TokenResponse login(LoginRequest request) {
		Usuario usuario = usuarioRepository.findByEmail(request.email())
				.orElseThrow(() -> new CredencialesInvalidasException("Email o contraseña incorrectos"));
		// Una cuenta que solo entra con Google no tiene contraseña: responde lo mismo que una contraseña equivocada,
		// para no contarle a nadie cómo entra cada cuenta.
		if (!usuario.isActivo()
				|| usuario.getPasswordHash() == null
				|| !passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
			throw new CredencialesInvalidasException("Email o contraseña incorrectos");
		}
		return emitirPar(usuario);
	}

	/**
	 * Entrar con Google. Tres casos, según lo que ya haya en la base:
	 *
	 * <ol>
	 *   <li>Una cuenta vinculada a esa cuenta de Google (por {@code sub}): entra.
	 *   <li>Una cuenta con ese correo, todavía sin Google: se vincula y entra, <b>solo si Google es el dueño del
	 *       correo</b> (ver {@link IdentidadGoogle#correoAutoritativo()}); si no, 409 y que entre con su contraseña.
	 *   <li>Ninguna: 404 "Cuenta no registrada", con el correo y el nombre, para que el frontend pregunte antes de
	 *       crearla. Crearla en silencio era el riesgo: quien entra sin querer con su Gmail personal en vez del
	 *       institucional quedaría con una cuenta vacía, y las invitaciones a proyectos, que van por correo, no le
	 *       llegarían.
	 * </ol>
	 */
	@Transactional
	public TokenResponse loginConGoogle(String credencial) {
		IdentidadGoogle identidad = verificarGoogle(credencial);
		Usuario usuario = cuentaDe(identidad)
				.orElseThrow(() -> new CuentaGoogleNoRegistradaException(identidad.email(), identidad.nombre()));
		return emitirPar(usuario);
	}

	/**
	 * Crear la cuenta tras la confirmación. Si entre las dos llamadas la cuenta ya apareció (doble clic, otra pestaña),
	 * no es un error: entra a la que hay.
	 */
	@Transactional
	public TokenResponse registrarConGoogle(GoogleRegistroRequest request) {
		IdentidadGoogle identidad = verificarGoogle(request.credential());
		Optional<Usuario> existente = cuentaDe(identidad);
		if (existente.isPresent()) {
			return emitirPar(existente.get());
		}
		validarCorreoParaRegistro(identidad.email());
		Usuario usuario = new Usuario();
		usuario.setNombre(nombreParaLaCuenta(request.nombre(), identidad));
		usuario.setEmail(identidad.email());
		usuario.setGoogleSub(identidad.sub());
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		return emitirPar(usuarioRepository.save(usuario));
	}

	/**
	 * Agregarle una contraseña a una cuenta que solo entra con Google, por si un día Google no está disponible.
	 *
	 * <p>Pide confirmar con Google en el momento, y no alcanza con estar logueado: si no, con un access token robado se
	 * podría fijar una contraseña y quedarse con la cuenta para siempre. El token tiene que ser de la misma cuenta de
	 * Google y recién emitido. No cierra las demás sesiones: no se cambió ninguna credencial, se agregó una.
	 */
	@Transactional
	public void definirPassword(Long usuarioId, DefinirPasswordRequest request) {
		Usuario usuario = usuarioRepository.findById(usuarioId)
				.orElseThrow(() -> new UsuarioNoEncontradoException(usuarioId));
		if (usuario.getPasswordHash() != null) {
			throw new PasswordYaDefinidaException();
		}
		IdentidadGoogle identidad = verificadorGoogle.verificar(request.credential());
		if (!identidad.sub().equals(usuario.getGoogleSub())) {
			throw new CredencialGoogleInvalidaException(
					"Esa no es la cuenta de Google vinculada a tu cuenta. Confirma con " + usuario.getEmail() + ".");
		}
		if (identidad.emitidoEn() == null
				|| identidad.emitidoEn().isBefore(Instant.now().minus(CONFIRMACION_GOOGLE_RECIENTE))) {
			throw new CredencialGoogleInvalidaException("La confirmación con Google ya no es reciente. Vuelve a confirmar.");
		}
		usuario.setPasswordHash(passwordEncoder.encode(request.passwordNueva()));
		auditoriaService.registrar(
				"USUARIO_PASSWORD_DEFINIDA", Map.of("usuarioId", usuario.getId(), "trasReseteo", false, "conGoogle", true));
	}

	/**
	 * Cierra la sesión de <b>este</b> dispositivo: revoca el access token y también el refresh token
	 * de su mismo par.
	 *
	 * <p>Hasta el 2026-09-21 revocaba solo el access, y el refresh seguía canjeable en
	 * {@code /auth/refresh} durante los siete días de su vida. O sea que "cerrar sesión" no cerraba
	 * la sesión: alcanzaba con un refresh para volver a entrar. Los tests no lo veían porque
	 * {@code logoutRevocaElAccessToken} comprobaba justamente lo único que sí funcionaba.
	 *
	 * <p>Se revocan los dos jti y <b>no</b> se incrementa {@code tokenGeneracion}, que sería la forma
	 * fácil de matar todo: eso cerraría también las sesiones de los demás dispositivos de esa
	 * persona, que no es lo que nadie espera al pulsar "cerrar sesión" acá. Para eso está cambiar la
	 * contraseña, que sí lo hace a propósito.
	 */
	@Transactional
	public void logout(String accessToken) {
		Claims claims = jwtService.validarYObtenerClaims(accessToken, TipoToken.ACCESS);
		revocar(claims);

		JwtService.RefreshEnlazado refresh = jwtService.obtenerRefreshEnlazado(claims);
		if (refresh != null) {
			revocarJti(jwtService.obtenerUsuarioId(claims), refresh.jti(), refresh.expiraEn());
		}
	}

	@Transactional
	public TokenResponse refrescar(RefreshRequest request) {
		Claims claims = jwtService.validarYObtenerClaims(request.refreshToken(), TipoToken.REFRESH);
		if (tokenRevocadoRepository.existsByTokenJti(claims.getId())) {
			throw new TokenInvalidoException("El refresh token ya fue utilizado o revocado");
		}
		Usuario usuario = usuarioRepository.findById(jwtService.obtenerUsuarioId(claims))
				.filter(Usuario::isActivo)
				.orElseThrow(() -> new TokenInvalidoException("El usuario ya no está activo"));
		if (jwtService.obtenerGeneracion(claims) != usuario.getTokenGeneracion()) {
			throw new TokenInvalidoException("El refresh token ya no es válido: la contraseña fue cambiada");
		}
		revocar(claims);
		return emitirPar(usuario);
	}

	@Transactional
	public void cambiarPassword(Long usuarioId, CambiarPasswordRequest request) {
		Usuario usuario = usuarioRepository.findById(usuarioId)
				.orElseThrow(() -> new UsuarioNoEncontradoException(usuarioId));
		if (usuario.getPasswordHash() == null) {
			throw new CuentaSinPasswordException();
		}
		if (!passwordEncoder.matches(request.passwordActual(), usuario.getPasswordHash())) {
			throw new ContrasenaActualIncorrectaException();
		}
		if (passwordEncoder.matches(request.passwordNueva(), usuario.getPasswordHash())) {
			throw new ContrasenaSinCambiosException();
		}
		usuario.setPasswordHash(passwordEncoder.encode(request.passwordNueva()));
		usuario.setTokenGeneracion(usuario.getTokenGeneracion() + 1);

		// Único lugar donde se apaga la marca de contraseña temporal. Si la cuenta venía de un
		// restablecimiento hecho por un administrador, acá se cierra ese paréntesis: desde este punto
		// la única persona que conoce la contraseña es su dueño, que es la condición para que
		// fase.preparado_por / revisado_por signifiquen algo.
		boolean veniaDeUnReseteo = usuario.isPasswordTemporal();
		usuario.setPasswordTemporal(false);

		// La bitácora ya registra el restablecimiento (USUARIO_PASSWORD_RESETEADO); sin esta otra
		// mitad la historia quedaría coja: constaría que a alguien le restablecieron la contraseña y
		// nunca que la definió, que es justo el dato que cierra el incidente. Registrar sin monitorear
		// no alcanza, y monitorear la mitad de una secuencia tampoco (ISO/IEC 27001 A.8.16).
		auditoriaService.registrar(
				"USUARIO_PASSWORD_DEFINIDA", Map.of("usuarioId", usuario.getId(), "trasReseteo", veniaDeUnReseteo));
	}

	private IdentidadGoogle verificarGoogle(String credencial) {
		IdentidadGoogle identidad = verificadorGoogle.verificar(credencial);
		if (!googleProperties.dominioPermitido(identidad.email())) {
			throw new DominioNoPermitidoException(identidad.email());
		}
		return identidad;
	}

	/** La cuenta de SAD-UCB de esta identidad de Google, vinculándola si hace falta y se puede. */
	private Optional<Usuario> cuentaDe(IdentidadGoogle identidad) {
		Optional<Usuario> porGoogle = usuarioRepository.findByGoogleSub(identidad.sub());
		if (porGoogle.isPresent()) {
			return porGoogle.map(AuthService::exigirActiva);
		}
		Optional<Usuario> porEmail = usuarioRepository.findByEmail(identidad.email());
		if (porEmail.isEmpty()) {
			return Optional.empty();
		}
		Usuario usuario = exigirActiva(porEmail.get());
		if (usuario.getGoogleSub() != null) {
			// El correo es el mismo pero la cuenta de Google es otra: típicamente, una cuenta de Google borrada y vuelta a
			// crear. No se pisa la vinculación sin que alguien lo decida.
			throw new CuentaGoogleEnConflictoException(
					"Tu cuenta de SAD-UCB está vinculada a otra cuenta de Google. Entra con tu contraseña o habla con un "
							+ "administrador.");
		}
		if (!identidad.correoAutoritativo()) {
			throw new CuentaGoogleEnConflictoException(
					"Ya hay una cuenta con " + identidad.email() + ". Entra con tu contraseña: este correo no es de Google, "
							+ "y por seguridad no se vincula solo.");
		}
		usuario.setGoogleSub(identidad.sub());
		// Revisión del 2026-11-29 (#3): no hay forma de saber quién puso esa contraseña. Antes cualquiera registraba un
		// correo ajeno con la suya, y al entrar el dueño con Google quedaba dentro de esa cuenta mientras el otro seguía
		// entrando. Google prueba que esta persona es la dueña del correo: la contraseña se borra y se cierran las
		// sesiones abiertas con ella. El dueño puede definir una nueva desde su perfil, confirmando con Google.
		usuario.setPasswordHash(null);
		usuario.setPasswordTemporal(false);
		usuario.setTokenGeneracion(usuario.getTokenGeneracion() + 1);
		auditoriaService.registrarComo(
				usuario.getId(),
				"USUARIO_GOOGLE_VINCULADO",
				Map.of("usuarioId", usuario.getId(), "email", usuario.getEmail()));
		return Optional.of(usuario);
	}

	/** Mismo resultado que el login con contraseña: una cuenta desactivada no entra por ningún camino. */
	private static Usuario exigirActiva(Usuario usuario) {
		if (!usuario.isActivo()) {
			throw new CredencialesInvalidasException("Tu cuenta está desactivada. Habla con un administrador.");
		}
		return usuario;
	}

	private static String nombreParaLaCuenta(String elegido, IdentidadGoogle identidad) {
		String nombre = elegido != null && !elegido.isBlank() ? elegido.strip() : identidad.nombre();
		if (nombre == null || nombre.isBlank()) {
			nombre = identidad.email().substring(0, identidad.email().indexOf('@'));
		}
		return nombre.length() > 150 ? nombre.substring(0, 150) : nombre;
	}

	/**
	 * El refresh se genera <b>primero</b> para poder grabarlo dentro del access token: es lo que
	 * después le permite a {@code logout} revocar los dos. Ver {@code JwtService.CLAIM_REFRESH_JTI}.
	 */
	private TokenResponse emitirPar(Usuario usuario) {
		TokenGenerado refresh = jwtService.generarRefreshToken(usuario);
		TokenGenerado access = jwtService.generarAccessToken(usuario, refresh);
		return new TokenResponse(access.valor(), refresh.valor());
	}

	private void revocar(Claims claims) {
		Long usuarioId = jwtService.obtenerUsuarioId(claims);
		OffsetDateTime expiraEn = claims.getExpiration().toInstant().atOffset(ZoneOffset.UTC);
		revocarJti(usuarioId, claims.getId(), expiraEn);
	}

	/**
	 * Revoca un jti suelto: el del refresh token enlazado, que no viene con {@code Claims} propios
	 * porque no llega en la petición.
	 *
	 * <p>Comprueba antes de insertar porque {@code token_revocado.token_jti} es {@code UNIQUE} y ese
	 * jti <b>puede estar ya revocado</b>: si alguien renovó la sesión y después cierra sesión con un
	 * access token viejo que todavía no venció, su refresh enlazado ya se revocó al rotar. Sin esta
	 * comprobación, ese logout terminaría en una violación de constraint — un 500 en la acción de
	 * cerrar sesión, que es de las peores para fallar.
	 */
	private void revocarJti(Long usuarioId, String jti, OffsetDateTime expiraEn) {
		if (tokenRevocadoRepository.existsByTokenJti(jti)) {
			return;
		}
		tokenRevocadoRepository.save(new TokenRevocado(usuarioId, jti, expiraEn));
	}
}
