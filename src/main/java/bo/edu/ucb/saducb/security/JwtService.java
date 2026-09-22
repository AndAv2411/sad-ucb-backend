package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

	private static final String CLAIM_TIPO = "tipo";
	private static final String CLAIM_ROL = "rol";
	private static final String CLAIM_GENERACION = "gen";

	/**
	 * El access token lleva grabado cuál es el refresh token de su mismo par: su jti y su
	 * vencimiento.
	 *
	 * <p>Existen para que cerrar sesión pueda revocar los dos. Sin esto, el backend no tenía forma de
	 * llegar de uno al otro —los dos jti son UUID independientes—, así que {@code logout} solo podía
	 * revocar el access token y el refresh seguía canjeable hasta siete días después de que el
	 * usuario creyera haber salido.
	 *
	 * <p>El vencimiento viaja como claim en vez de calcularse al revocar ({@code iat} más los días
	 * configurados) porque la configuración puede cambiar: si mañana se bajan de 7 días a 3, ese
	 * cálculo le pondría a un token viejo una fecha anterior a la real, y una futura purga de
	 * {@code token_revocado} borraría su fila mientras el token todavía vale — devolviéndole validez
	 * a algo revocado. Diez bytes por token evitan ese agujero.
	 */
	private static final String CLAIM_REFRESH_JTI = "rjti";

	private static final String CLAIM_REFRESH_EXP = "rexp";

	private final SecretKey clave;
	private final long accessTokenExpirationMinutes;
	private final long refreshTokenExpirationDays;

	public JwtService(
			@Value("${sad-ucb.jwt.secret}") String secret,
			@Value("${sad-ucb.jwt.access-token-expiration-minutes}") long accessTokenExpirationMinutes,
			@Value("${sad-ucb.jwt.refresh-token-expiration-days}") long refreshTokenExpirationDays) {
		this.clave = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		this.accessTokenExpirationMinutes = accessTokenExpirationMinutes;
		this.refreshTokenExpirationDays = refreshTokenExpirationDays;
	}

	/**
	 * Access token enlazado con el refresh de su mismo par, para que {@code logout} pueda revocar los
	 * dos. Ver {@link #CLAIM_REFRESH_JTI}.
	 */
	public TokenGenerado generarAccessToken(Usuario usuario, TokenGenerado refresh) {
		Instant expira = Instant.now().plusSeconds(accessTokenExpirationMinutes * 60);
		return generar(usuario, TipoToken.ACCESS, expira, refresh);
	}

	public TokenGenerado generarRefreshToken(Usuario usuario) {
		Instant expira = Instant.now().plusSeconds(refreshTokenExpirationDays * 24 * 60 * 60);
		return generar(usuario, TipoToken.REFRESH, expira, null);
	}

	private TokenGenerado generar(Usuario usuario, TipoToken tipo, Instant expira, TokenGenerado refresh) {
		String jti = UUID.randomUUID().toString();
		var builder = Jwts.builder()
				.subject(usuario.getId().toString())
				.id(jti)
				.claim(CLAIM_TIPO, tipo.name())
				.claim(CLAIM_ROL, usuario.getRolSistema().name())
				.claim(CLAIM_GENERACION, usuario.getTokenGeneracion())
				.issuedAt(Date.from(Instant.now()))
				.expiration(Date.from(expira));
		if (refresh != null) {
			builder.claim(CLAIM_REFRESH_JTI, refresh.jti())
					.claim(CLAIM_REFRESH_EXP, refresh.expiraEn().toEpochSecond());
		}
		return new TokenGenerado(builder.signWith(clave).compact(), jti, OffsetDateTime.ofInstant(expira, ZoneOffset.UTC));
	}

	public Claims validarYObtenerClaims(String token, TipoToken tipoEsperado) {
		Claims claims;
		try {
			claims = Jwts.parser()
					.verifyWith(clave)
					.build()
					.parseSignedClaims(token)
					.getPayload();
		} catch (JwtException | IllegalArgumentException ex) {
			throw new TokenInvalidoException("El token es inválido o expiró");
		}
		String tipo = claims.get(CLAIM_TIPO, String.class);
		if (!tipoEsperado.name().equals(tipo)) {
			// Mismo mensaje que un token inválido o vencido: decir qué tipo se esperaba le explica a quien prueba
			// tokens cómo distingue el sistema los access de los refresh.
			throw new TokenInvalidoException("El token es inválido o expiró");
		}
		return claims;
	}

	public Long obtenerUsuarioId(Claims claims) {
		return Long.valueOf(claims.getSubject());
	}

	public int obtenerGeneracion(Claims claims) {
		return claims.get(CLAIM_GENERACION, Integer.class);
	}

	/**
	 * El refresh token del mismo par que este access token, o {@code null} si no lo lleva.
	 *
	 * <p>Devuelve {@code null} —en vez de fallar— porque los access tokens emitidos antes del
	 * 2026-09-21 no tienen estos claims. Quien los use tiene que poder cerrar sesión igual, aunque
	 * solo se le revoque el access; es una ventana de treinta minutos, lo que dura un access token.
	 */
	public RefreshEnlazado obtenerRefreshEnlazado(Claims claims) {
		String jti = claims.get(CLAIM_REFRESH_JTI, String.class);
		Long expiraEnSegundos = claims.get(CLAIM_REFRESH_EXP, Long.class);
		if (jti == null || expiraEnSegundos == null) {
			return null;
		}
		return new RefreshEnlazado(jti, OffsetDateTime.ofInstant(Instant.ofEpochSecond(expiraEnSegundos), ZoneOffset.UTC));
	}

	/** El jti y el vencimiento del refresh token que viaja grabado dentro de un access token. */
	public record RefreshEnlazado(String jti, OffsetDateTime expiraEn) {
	}
}
