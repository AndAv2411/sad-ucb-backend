package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.Emails;
import bo.edu.ucb.saducb.common.exception.CredencialGoogleInvalidaException;
import bo.edu.ucb.saducb.common.exception.GoogleNoDisponibleException;
import bo.edu.ucb.saducb.modules.seguridad.config.GoogleProperties;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Verifica el ID token que Google le entrega al navegador en "Iniciar sesión con Google".
 *
 * <p>Comprueba lo que exige OpenID Connect para confiar en un ID token: la <b>firma</b>, contra las claves públicas que
 * Google publica (se descargan una vez y quedan en caché); el <b>emisor</b>; la <b>audiencia</b>, que tiene que ser
 * nuestro Client ID; y el <b>vencimiento</b>. La audiencia es la comprobación que más importa: sin ella, un token que
 * Google emitió para cualquier otra web con su botón serviría para entrar acá.
 *
 * <p>Después de esto Google ya no participa: quien llama emite los tokens propios del sistema, igual que el login con
 * contraseña.
 */
@Component
@EnableConfigurationProperties(GoogleProperties.class)
public class VerificadorGoogle {

	private static final Logger log = LoggerFactory.getLogger(VerificadorGoogle.class);

	/** Google firma con cualquiera de las dos formas del emisor. */
	private static final Set<String> EMISORES = Set.of("https://accounts.google.com", "accounts.google.com");

	private final GoogleProperties propiedades;
	private volatile NimbusJwtDecoder decodificador;

	public VerificadorGoogle(GoogleProperties propiedades) {
		this.propiedades = propiedades;
		if (!propiedades.configurado()) {
			log.info("sad-ucb.google.client-id está vacío: el inicio de sesión con Google queda deshabilitado (503)");
		}
	}

	public IdentidadGoogle verificar(String credencial) {
		if (!propiedades.configurado()) {
			throw new GoogleNoDisponibleException("El inicio de sesión con Google no está habilitado en este servidor.");
		}
		Jwt jwt;
		try {
			jwt = decodificador().decode(credencial);
		} catch (BadJwtException ex) {
			// Firma, emisor, audiencia, vencimiento o formato: el token no vale. El motivo exacto va al log, no a la
			// respuesta.
			log.info("ID token de Google rechazado: {}", ex.getMessage());
			throw new CredencialGoogleInvalidaException(
					"Google no confirmó tu identidad. Vuelve a intentarlo con el botón de Google.");
		} catch (JwtException ex) {
			// Cualquier otra cosa es no haber podido hablar con Google (bajar sus claves), no un token malo.
			log.warn("No se pudo verificar el ID token de Google", ex);
			throw new GoogleNoDisponibleException("No se pudo verificar tu identidad con Google. Inténtalo en unos minutos.");
		}

		String email = jwt.getClaimAsString("email");
		if (email == null || email.isBlank() || jwt.getSubject() == null) {
			throw new CredencialGoogleInvalidaException("Google no compartió tu correo. Vuelve a intentarlo.");
		}
		if (!esVerdadero(jwt.getClaims().get("email_verified"))) {
			throw new CredencialGoogleInvalidaException("Google todavía no verificó este correo, así que no se puede usar para entrar.");
		}
		return new IdentidadGoogle(
				jwt.getSubject(),
				Emails.normalizar(email),
				jwt.getClaimAsString("name"),
				jwt.getClaimAsString("hd"),
				jwt.getIssuedAt());
	}

	private NimbusJwtDecoder decodificador() {
		NimbusJwtDecoder actual = decodificador;
		if (actual == null) {
			synchronized (this) {
				actual = decodificador;
				if (actual == null) {
					actual = crearDecodificador();
					decodificador = actual;
				}
			}
		}
		return actual;
	}

	private NimbusJwtDecoder crearDecodificador() {
		SimpleClientHttpRequestFactory http = new SimpleClientHttpRequestFactory();
		http.setConnectTimeout(Duration.ofSeconds(5));
		http.setReadTimeout(Duration.ofSeconds(10));
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(propiedades.jwksUri())
				.restOperations(new RestTemplate(http))
				.build();

		String clientId = propiedades.clientId().strip();
		OAuth2TokenValidator<Jwt> emisor = jwt -> EMISORES.contains(jwt.getClaimAsString(JwtClaimNames.ISS))
				? OAuth2TokenValidatorResult.success()
				: OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Emisor que no es Google", null));
		OAuth2TokenValidator<Jwt> audiencia = jwt -> {
			List<String> aud = jwt.getAudience();
			return aud != null && aud.contains(clientId)
					? OAuth2TokenValidatorResult.success()
					: OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Emitido para otra aplicación", null));
		};
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), emisor, audiencia));
		return decoder;
	}

	private static boolean esVerdadero(Object valor) {
		return Boolean.TRUE.equals(valor) || "true".equals(valor);
	}
}
