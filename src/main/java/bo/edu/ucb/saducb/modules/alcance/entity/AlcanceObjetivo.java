package bo.edu.ucb.saducb.modules.alcance.entity;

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

@Entity
@Table(name = "alcance_objetivo")
@Getter
@Setter
public class AlcanceObjetivo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "objetivo_principal")
	private String objetivoPrincipal;

	@Column(name = "objetivos_especificos")
	private String objetivosEspecificos;

	@Column(name = "alcance_trabajo")
	private String alcanceTrabajo;

	/** V43 (2026-10-01): basado en riesgos, sustantivo, de cumplimiento... Texto libre. */
	@Column(name = "enfoque_auditoria")
	private String enfoqueAuditoria;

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
