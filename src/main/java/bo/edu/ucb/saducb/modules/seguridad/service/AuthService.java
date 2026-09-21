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

	@Transactional
	public void logout(String accessToken) {
		Claims claims = jwtService.validarYObtenerClaims(accessToken, TipoToken.ACCESS);
		revocar(claims);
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

	private TokenResponse emitirPar(Usuario usuario) {
		TokenGenerado access = jwtService.generarAccessToken(usuario);
		TokenGenerado refresh = jwtService.generarRefreshToken(usuario);
		return new TokenResponse(access.valor(), refresh.valor());
	}

	private void revocar(Claims claims) {
		Long usuarioId = jwtService.obtenerUsuarioId(claims);
		OffsetDateTime expiraEn = claims.getExpiration().toInstant().atOffset(ZoneOffset.UTC);
		tokenRevocadoRepository.save(new TokenRevocado(usuarioId, claims.getId(), expiraEn));
	}
}
