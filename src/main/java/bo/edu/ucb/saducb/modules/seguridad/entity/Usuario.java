package bo.edu.ucb.saducb.modules.seguridad.entity;

import bo.edu.ucb.saducb.common.Emails;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "usuario")
@Getter
@Setter
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "nombre", nullable = false, length = 150)
	private String nombre;

	@Column(name = "email", nullable = false, unique = true, length = 150)
	private String email;

	/** {@code null} en las cuentas que solo entran con Google (V40). Toda cuenta tiene esto o {@link #googleSub}. */
	@Column(name = "password_hash", length = 255)
	private String passwordHash;

	/**
	 * El {@code sub} de la cuenta de Google vinculada, o {@code null}. Es lo que reconoce a la persona al entrar con
	 * Google —no el email, que puede cambiar en cualquiera de los dos lados—. Ver AuthService.loginConGoogle.
	 */
	@Column(name = "google_sub", unique = true, length = 255)
	private String googleSub;

	@Enumerated(EnumType.STRING)
	@Column(name = "rol_sistema", nullable = false, length = 20)
	private RolSistema rolSistema = RolSistema.USUARIO;

	@Column(name = "activo", nullable = false)
	private boolean activo = true;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	/**
	 * Cada access/refresh token lleva grabado el valor de este contador al momento de emitirse (claim
	 * "gen", ver JwtService) — JwtAuthenticationFilter y AuthService.refrescar solo aceptan un token
	 * cuyo "gen" coincida exactamente con el valor actual. Cambiar la contraseña lo incrementa, lo que
	 * invalida de una sola vez cualquier sesión abierta en otros dispositivos sin tener que rastrear
	 * cada token emitido. Se prefirió un contador entero a comparar contra una marca de tiempo porque el
	 * claim "iat" de un JWT es un NumericDate en segundos (RFC 7519, sin fracción): comparar contra un
	 * timestamp de mayor precisión deja una ventana de un segundo en la que un token viejo puede seguir
	 * pareciendo válido si se emitió en el mismo segundo que el cambio.
	 */
	@Column(name = "token_generacion", nullable = false)
	private int tokenGeneracion = 0;

	/**
	 * TRUE mientras la contraseña vigente sea la que un ADMINISTRADOR generó al restablecerla
	 * (POST /usuarios/{id}/resetear-password). La cuenta puede iniciar sesión, pero
	 * PasswordTemporalFilter le responde 403 a todo salvo ver su perfil, cambiar su contraseña y
	 * cerrar sesión, hasta que defina una propia.
	 *
	 * <p>Existe porque el sistema no manda correos: la contraseña nueva se la entrega un
	 * administrador a mano, así que hay un rato en el que otra persona la conoce. Esta marca es lo
	 * que hace que ese rato termine. Sin ella, quien administra quedaría sabiendo para siempre una
	 * credencial válida de alguien más, y con ella podría preparar o aprobar fases haciéndose pasar
	 * por esa persona — que es exactamente lo que fase.preparado_por / revisado_por existen para
	 * poder probar.
	 *
	 * <p>Se apaga en un solo lugar: AuthService.cambiarPassword.
	 */
	@Column(name = "password_temporal", nullable = false)
	private boolean passwordTemporal = false;

	// Reemplaza al setter de Lombok: cualquier camino que asigne un email (servicios, bootstrap de rescate, tests)
	// lo guarda en su forma canónica, aunque no haya pasado por un DTO.
	public void setEmail(String email) {
		this.email = Emails.normalizar(email);
	}

	@PrePersist
	void alCrear() {
		OffsetDateTime ahora = OffsetDateTime.now();
		creadoEn = ahora;
		actualizadoEn = ahora;
	}

	@PreUpdate
	void alActualizar() {
		actualizadoEn = OffsetDateTime.now();
	}
}
