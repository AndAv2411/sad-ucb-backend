package bo.edu.ucb.saducb.modules.actividad.entity;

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
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Una entrada de la bitácora del proyecto (V59). Solo se escribe: nadie la edita ni la borra (se va con el proyecto).
 * El {@code detalle} lo serializa Hibernate con Jackson, así que un texto con saltos de línea o comillas no puede
 * romper el JSONB (a diferencia del JSON armado a mano de la bitácora del sistema hasta el 2026-10-09).
 */
@Entity
@Table(name = "actividad_proyecto")
@Getter
@NoArgsConstructor
public class ActividadProyecto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false, updatable = false)
	private Long proyectoId;

	@Column(name = "fase_id", updatable = false)
	private Long faseId;

	@Column(name = "usuario_id", updatable = false)
	private Long usuarioId;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo", nullable = false, length = 60, updatable = false)
	private TipoActividad tipo;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "detalle", nullable = false, updatable = false)
	private Map<String, Object> detalle;

	@Column(name = "reconstruida", nullable = false, updatable = false)
	private boolean reconstruida;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	public ActividadProyecto(Long proyectoId, Long faseId, Long usuarioId, TipoActividad tipo, Map<String, Object> detalle) {
		this.proyectoId = proyectoId;
		this.faseId = faseId;
		this.usuarioId = usuarioId;
		this.tipo = tipo;
		this.detalle = detalle;
	}

	@PrePersist
	void alCrear() {
		creadoEn = OffsetDateTime.now();
	}
}
