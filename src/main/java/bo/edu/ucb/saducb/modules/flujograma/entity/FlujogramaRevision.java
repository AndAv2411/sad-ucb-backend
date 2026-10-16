package bo.edu.ucb.saducb.modules.flujograma.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * La última decisión sobre el flujograma de un ciclo de la 3.2 (V63, P8), con los archivos que se vieron al tomarla.
 * Vale mientras los flujogramas vigentes del ciclo sigan siendo esos; si cambian, el ciclo está pendiente.
 */
@Entity
@Table(name = "flujograma_revision")
@Getter
@Setter
public class FlujogramaRevision {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	@Column(name = "ciclo_id", nullable = false, updatable = false)
	private Long cicloId;

	/** Solo {@code APROBADO} o {@code RECHAZADO}. */
	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 10)
	private EstadoFlujograma estado;

	@Column(name = "motivo")
	private String motivo;

	/** Los ids de los flujogramas vigentes del ciclo al decidir, ordenados. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "evidencia_ids", nullable = false)
	private List<Long> evidenciaIds = new ArrayList<>();

	@Column(name = "revisado_por", nullable = false)
	private Long revisadoPor;

	@Column(name = "revisado_en", nullable = false)
	private OffsetDateTime revisadoEn;
}
