package bo.edu.ucb.saducb.modules.cuestionario.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Las observaciones de un grupo del cuestionario al llenarlo (V62, P7): una por sección, o por el grupo de sin sección
 * ({@code seccionId} null), de un ciclo o de las sin ciclo ({@code cicloId} null). La base no deja dos del mismo grupo
 * (UNIQUE NULLS NOT DISTINCT).
 */
@Entity
@Table(name = "cuestionario_observacion")
@Getter
@Setter
public class CuestionarioObservacion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	@Column(name = "ciclo_id", updatable = false)
	private Long cicloId;

	@Column(name = "seccion_id", updatable = false)
	private Long seccionId;

	@Column(name = "texto", nullable = false)
	private String texto;

	@Column(name = "actualizado_por", nullable = false)
	private Long actualizadoPor;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
