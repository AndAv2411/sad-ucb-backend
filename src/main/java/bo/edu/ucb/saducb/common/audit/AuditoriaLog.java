package bo.edu.ucb.saducb.common.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "auditoria_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditoriaLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "usuario_id")
	private Long usuarioId;

	@Column(name = "proyecto_id")
	private Long proyectoId;

	@Column(name = "accion", nullable = false, length = 100)
	private String accion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "detalle")
	private String detalle;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	public AuditoriaLog(Long usuarioId, Long proyectoId, String accion, String detalle) {
		this.usuarioId = usuarioId;
		this.proyectoId = proyectoId;
		this.accion = accion;
		this.detalle = detalle;
	}

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
	}
}
