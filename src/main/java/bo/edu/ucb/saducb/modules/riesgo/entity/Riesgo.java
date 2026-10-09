package bo.edu.ucb.saducb.modules.riesgo.entity;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.FetchType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "riesgo")
@Getter
@Setter
public class Riesgo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	@Column(name = "descripcion", nullable = false)
	private String descripcion;

	/** El ciclo de auditoría del proyecto al que pertenece (V35; antes era una categoría de texto libre). */
	@Column(name = "ciclo_id")
	private Long cicloId;

	/** Solo para leer el nombre: lo que se escribe es {@link #cicloId}. */
	@ManyToOne(fetch = FetchType.EAGER)
	@JoinColumn(name = "ciclo_id", insertable = false, updatable = false)
	@Setter(AccessLevel.NONE)
	private CicloAuditoria ciclo;

	@Enumerated(EnumType.STRING)
	@Column(name = "manejo_riesgo", length = 30)
	private ManejoRiesgo manejoRiesgo;

	@Column(name = "impacto")
	private Short impacto;

	@Column(name = "probabilidad")
	private Short probabilidad;

	/** Columna GENERATED ALWAYS AS (impacto * probabilidad) STORED en Postgres — nunca se escribe desde Java. */
	@Generated(event = {EventType.INSERT, EventType.UPDATE})
	@Column(name = "puntuacion", insertable = false, updatable = false)
	private Short puntuacion;

	/**
	 * Modelo de riesgo de auditoría (ver {@code ModeloRiesgoAuditoria}). El inherente no se guarda: se deriva de la
	 * puntuación. El de detección sí, porque el sistema lo sugiere pero lo decide el auditor.
	 */
	@Enumerated(EnumType.STRING)
	@Column(name = "riesgo_control", length = 20)
	private NivelRiesgo riesgoControl;

	@Enumerated(EnumType.STRING)
	@Column(name = "riesgo_deteccion", length = 20)
	private NivelRiesgo riesgoDeteccion;

	@Column(name = "estrategia_control")
	private String estrategiaControl;

	@Column(name = "comentarios")
	private String comentarios;

	/** V43 (2026-10-01): por qué ese impacto y esa probabilidad. */
	@Column(name = "justificacion_nivel")
	private String justificacionNivel;

	@Column(name = "sugerido_por_ia", nullable = false)
	private boolean sugeridoPorIa = false;

	/**
	 * Aceptado de una sugerencia que la IA no apoyó en una norma de la base (V54): procedencia, como sugeridoPorIa; se
	 * fija al crear y no cambia al editar.
	 */
	@Column(name = "sin_respaldo_normativo", nullable = false)
	private boolean sinRespaldoNormativo = false;

	/** Por qué se aceptó la sugerencia de la IA (V33). Solo en riesgos con sugeridoPorIa. */
	@Column(name = "justificacion_aceptacion")
	private String justificacionAceptacion;

	@Column(name = "referencia_nia", length = 200)
	private String referenciaNia;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	/** El nombre del ciclo, o null sin ciclo. */
	public String getCicloNombre() {
		return ciclo == null ? null : ciclo.getNombre();
	}

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
