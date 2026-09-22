package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.audit.AuditoriaService;
import bo.edu.ucb.saducb.common.exception.ContrasenaActualIncorrectaException;
import bo.edu.ucb.saducb.common.exception.ContrasenaSinCambiosException;
import bo.edu.ucb.saducb.common.exception.CredencialesInvalidasException;
import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.seguridad.dto.CambiarPasswordRequest;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private final UsuarioRepository usuarioRepository;
	private final TokenRevocadoRepository tokenRevocadoRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final AuditoriaService auditoriaService;

	public AuthService(
			UsuarioRepository usuarioRepository,
			TokenRevocadoRepository tokenRevocadoRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService,
			AuditoriaService auditoriaService) {
		this.usuarioRepository = usuarioRepository;
		this.tokenRevocadoRepository = tokenRevocadoRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.auditoriaService = auditoriaService;
	}

	@Transactional
	public UsuarioResponse registrar(RegisterRequest request) {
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

	public TokenResponse login(LoginRequest request) {
		Usuario usuario = usuarioRepository.findByEmail(request.email())
				.orElseThrow(() -> new CredencialesInvalidasException("Email o contraseña incorrectos"));
		if (!usuario.isActivo() || !passwordEncoder.matches(request.password(), usuario.getPasswordHash())) {
			throw new CredencialesInvalidasException("Email o contraseña incorrectos");
		}
		return emitirPar(usuario);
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
