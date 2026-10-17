package bo.edu.ucb.saducb.modules.seguridad;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Google falso para los tests: publica una clave pública propia en {@code /certs} con el mismo formato que Google
 * (JWKS) y firma ID tokens con la privada. Así se prueba la verificación de verdad —firma, emisor, audiencia,
 * vencimiento—, no un sustituto que acepte cualquier cosa.
 */
public final class GoogleFalso {

	public static final String CLIENT_ID = "cliente-de-prueba.apps.googleusercontent.com";
	private static final String KID = "clave-de-prueba";

	private final HttpServer servidor;
	private final KeyPair claves = generarClaves();
	/** Una clave que Google "no publicó": lo que firme no tiene que pasar. */
	private final KeyPair clavesAjenas = generarClaves();

	private GoogleFalso(HttpServer servidor) {
		this.servidor = servidor;
	}

	public static GoogleFalso iniciar() {
		try {
			HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			GoogleFalso falso = new GoogleFalso(servidor);
			servidor.createContext("/certs", falso::publicarClaves);
			servidor.start();
			return falso;
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	public String jwksUri() {
		return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/certs";
	}

	public void detener() {
		servidor.stop(0);
	}

	/** Un ID token válido de una cuenta personal (sin {@code hd}). */
	public String idToken(String sub, String email) {
		return idToken(sub, email, Map.of());
	}

	/**
	 * Un ID token con los claims por defecto de Google, cambiando los que se indiquen. {@code iat} y {@code exp} van como
	 * {@link Instant}.
	 */
	public String idToken(String sub, String email, Map<String, Object> cambios) {
		return firmar(sub, email, cambios, claves.getPrivate());
	}

	public String idTokenFirmadoConOtraClave(String sub, String email) {
		return firmar(sub, email, Map.of(), clavesAjenas.getPrivate());
	}

	private String firmar(String sub, String email, Map<String, Object> cambios, PrivateKey clave) {
		Instant ahora = Instant.now();
		Map<String, Object> c = new HashMap<>();
		c.put("iss", "https://accounts.google.com");
		c.put("aud", CLIENT_ID);
		c.put("email_verified", true);
		c.put("name", "Persona de Prueba");
		c.put("iat", ahora);
		c.put("exp", ahora.plus(Duration.ofHours(1)));
		c.putAll(cambios);

		JwtBuilder jwt = Jwts.builder().header().keyId(KID).and().subject(sub).claim("email", email);
		c.forEach((nombre, valor) -> {
			switch (nombre) {
				case "iss" -> jwt.issuer((String) valor);
				case "aud" -> jwt.audience().add((String) valor);
				case "iat" -> jwt.issuedAt(Date.from((Instant) valor));
				case "exp" -> jwt.expiration(Date.from((Instant) valor));
				default -> jwt.claim(nombre, valor);
			}
		});
		return jwt.signWith(clave, Jwts.SIG.RS256).compact();
	}

	private void publicarClaves(HttpExchange intercambio) throws IOException {
		RSAPublicKey publica = (RSAPublicKey) claves.getPublic();
		String jwks = """
				{"keys":[{"kty":"RSA","alg":"RS256","use":"sig","kid":"%s","n":"%s","e":"%s"}]}"""
				.formatted(KID, base64Url(publica.getModulus()), base64Url(publica.getPublicExponent()));
		byte[] cuerpo = jwks.getBytes(StandardCharsets.UTF_8);
		intercambio.getResponseHeaders().add("Content-Type", "application/json");
		intercambio.sendResponseHeaders(200, cuerpo.length);
		try (OutputStream salida = intercambio.getResponseBody()) {
			salida.write(cuerpo);
		}
	}

	/** Entero sin signo, big-endian, en base64url sin relleno: el formato de "n" y "e" en un JWK (RFC 7518). */
	private static String base64Url(BigInteger valor) {
		byte[] bytes = valor.toByteArray();
		if (bytes.length > 1 && bytes[0] == 0) {
			bytes = Arrays.copyOfRange(bytes, 1, bytes.length);
		}
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static KeyPair generarClaves() {
		try {
			KeyPairGenerator generador = KeyPairGenerator.getInstance("RSA");
			generador.initialize(2048);
			return generador.generateKeyPair();
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
