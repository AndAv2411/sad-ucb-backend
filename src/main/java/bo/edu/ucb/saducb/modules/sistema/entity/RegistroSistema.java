package bo.edu.ucb.saducb.modules.sistema.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Un error técnico reciente, para «Estado del sistema» (V66): un 500 del backend, una falla del servicio de IA o un
 * error del navegador que reportó el frontend. Nunca lleva cuerpos de peticiones, contraseñas ni tokens.
 */
@Entity
@Table(name = "registro_sistema")
@Getter
@Setter
public class RegistroSistema {

	public enum Origen {
		BACKEND,
		FRONTEND,
		IA
	}

	public enum Nivel {
		ERROR,
		ADVERTENCIA
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Enumerated(EnumType.STRING)
	@Column(name = "origen", nullable = false, length = 10)
	private Origen origen;

	@Enumerated(EnumType.STRING)
	@Column(name = "nivel", nullable = false, length = 12)
	private Nivel nivel;

	/** La que se le mostró al usuario y va en la cabecera X-Referencia; null si no hubo petición. */
	@Column(name = "referencia", length = 16)
	private String referencia;

	@Column(name = "mensaje", nullable = false, length = 1000)
	private String mensaje;

	/** La traza recortada (del backend o del navegador), o la causa técnica de una falla de la IA. */
	@Column(name = "detalle")
	private String detalle;

	/** «POST /api/v1/…» en el backend, o la ruta de la pantalla en el frontend; siempre sin query string. */
	@Column(name = "ruta", length = 500)
	private String ruta;

	@Column(name = "estado_http")
	private Short estadoHttp;

	@Column(name = "usuario_id")
	private Long usuarioId;

	@Column(name = "navegador", length = 300)
	private String navegador;

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
	}
}
