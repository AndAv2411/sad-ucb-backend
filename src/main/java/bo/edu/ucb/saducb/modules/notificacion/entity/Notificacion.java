package bo.edu.ucb.saducb.modules.notificacion.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "notificacion")
@Getter
@Setter
public class Notificacion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	@Column(name = "proyecto_id")
	private Long proyectoId;

	@Column(name = "fase_id")
	private Long faseId;

	@Column(name = "mensaje", nullable = false, length = 500)
	private String mensaje;

	/** Quién hizo la acción que se avisa (V44); null en las anteriores y en las del propio sistema. */
	@Column(name = "actor_id")
	private Long actorId;

	@Column(name = "leido", nullable = false)
	private boolean leido = false;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
	}
}
