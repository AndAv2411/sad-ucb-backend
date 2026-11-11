package bo.edu.ucb.saducb.modules.riesgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * La evaluación de los factores de riesgo de fraude de la sub-fase 4.3 (V72): una por sub-fase. {@code respuestas}
 * va por código de {@link FactorFraude}: {@code {"I1": {"respuesta": "SI", "observacion": "…"}}}; los factores sin
 * responder no aparecen.
 */
@Entity
@Table(name = "evaluacion_fraude")
@Getter
@Setter
public class EvaluacionFraude {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "respuestas", nullable = false)
	private Map<String, Map<String, String>> respuestas = new HashMap<>();

	@Column(name = "conclusion")
	private String conclusion;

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
