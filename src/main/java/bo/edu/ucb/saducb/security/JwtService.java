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

	public TokenGenerado generarAccessToken(Usuario usuario) {
		Instant expira = Instant.now().plusSeconds(accessTokenExpirationMinutes * 60);
		return generar(usuario, TipoToken.ACCESS, expira);
	}

	public TokenGenerado generarRefreshToken(Usuario usuario) {
		Instant expira = Instant.now().plusSeconds(refreshTokenExpirationDays * 24 * 60 * 60);
		return generar(usuario, TipoToken.REFRESH, expira);
	}

	private TokenGenerado generar(Usuario usuario, TipoToken tipo, Instant expira) {
		String jti = UUID.randomUUID().toString();
		String valor = Jwts.builder()
				.subject(usuario.getId().toString())
				.id(jti)
				.claim(CLAIM_TIPO, tipo.name())
				.claim(CLAIM_ROL, usuario.getRolSistema().name())
				.claim(CLAIM_GENERACION, usuario.getTokenGeneracion())
				.issuedAt(Date.from(Instant.now()))
				.expiration(Date.from(expira))
				.signWith(clave)
				.compact();
		return new TokenGenerado(valor, jti, OffsetDateTime.ofInstant(expira, ZoneOffset.UTC));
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
}
