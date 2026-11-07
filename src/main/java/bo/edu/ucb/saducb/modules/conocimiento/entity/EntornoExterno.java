package bo.edu.ucb.saducb.modules.conocimiento.entity;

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
@Table(name = "entorno_externo")
@Getter
@Setter
public class EntornoExterno {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "sector_economico")
	private String sectorEconomico;

	/** Entorno legal del NEGOCIO: quién regula a la entidad y qué le exige (ASFI, Ley 393, SIN). */
	@Column(name = "marco_regulatorio")
	private String marcoRegulatorio;

	/** Marco técnico del TRABAJO: bajo qué normas se preparan (NIIF) y se auditan (NIA). */
	@Column(name = "marco_normativo")
	private String marcoNormativo;

	@Column(name = "factores_economicos_actuales")
	private String factoresEconomicosActuales;

	@Column(name = "objetivos_estrategias")
	private String objetivosEstrategias;

	/** V69 (NIA 250): cómo cumple la entidad sus leyes y regulaciones, y el riesgo de incumplirlas. */
	@Column(name = "cumplimiento_leyes")
	private String cumplimientoLeyes;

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
