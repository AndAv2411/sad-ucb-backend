package bo.edu.ucb.saducb.modules.fase.entity;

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
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "fase_historial")
@Getter
@Setter
@NoArgsConstructor
public class FaseHistorial {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	@Enumerated(EnumType.STRING)
	@Column(name = "estado_anterior", length = 20)
	private EstadoFase estadoAnterior;

	@Enumerated(EnumType.STRING)
	// Nullable desde V25: retirar una sub-fase que nunca se observó la devuelve a NULL ("Por iniciar").
	@Column(name = "estado_nuevo", length = 20)
	private EstadoFase estadoNuevo;

	@Column(name = "comentario")
	private String comentario;

	/** El operativo la retiró de revisión (V25): no la revisó nadie, aunque quede PREPARADO → OBSERVADO. */
	@Column(name = "retirada", nullable = false)
	private boolean retirada;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	public FaseHistorial(Long faseId, EstadoFase estadoAnterior, EstadoFase estadoNuevo, String comentario, Long usuarioId) {
		this.faseId = faseId;
		this.estadoAnterior = estadoAnterior;
		this.estadoNuevo = estadoNuevo;
		this.comentario = comentario;
		this.usuarioId = usuarioId;
	}

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
	}
}
