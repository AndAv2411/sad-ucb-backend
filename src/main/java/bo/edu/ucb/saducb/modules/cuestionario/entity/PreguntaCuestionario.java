package bo.edu.ucb.saducb.modules.cuestionario.entity;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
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

/**
 * Una pregunta del cuestionario de control interno de la 3.1, de un ciclo (V48, B4 del Dr. Mendoza). La revisan un
 * gerente, un supervisor o el socio: la aprueban o la rechazan con un motivo. Las reglas están en
 * {@code PreguntaCuestionarioService}.
 */
@Entity
@Table(name = "cuestionario_pregunta")
@Getter
@Setter
public class PreguntaCuestionario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	/** Null: una pregunta sin ciclo (V58), en su sección aparte de la 3.1. */
	@Column(name = "ciclo_id", updatable = false)
	private Long cicloId;

	/** Solo para leer el nombre: lo que se escribe es {@link #cicloId}. */
	@ManyToOne(fetch = FetchType.EAGER)
	@JoinColumn(name = "ciclo_id", insertable = false, updatable = false)
	@Setter(AccessLevel.NONE)
	private CicloAuditoria ciclo;

	@Column(name = "texto", nullable = false)
	private String texto;

	/** Su sección dentro del ciclo (V61, P4), o null: sin sección. Se cambia al reordenar. */
	@Column(name = "seccion_id")
	private Long seccionId;

	/**
	 * Su posición en el ciclo (V61, P3): el número que se ve sale de acá. La reescribe el reordenamiento sin tocar la
	 * versión: mover una pregunta no es editarla.
	 */
	@Column(name = "orden", nullable = false)
	private int orden;

	/** La pregunta del banco de la que se copió (V57); null si se escribió a mano o si la borraron del banco. */
	@Column(name = "banco_pregunta_id", updatable = false)
	private Long bancoPreguntaId;

	/** Agregada desde una sugerencia de la IA (V74). Procedencia: se fija al crear y no cambia al editar. */
	@Column(name = "sugerido_por_ia", nullable = false, updatable = false)
	private boolean sugeridoPorIa = false;

	/** La sugerencia agregada no traía una fuente de la base de conocimientos (V74). Solo con sugeridoPorIa. */
	@Column(name = "sin_respaldo_normativo", nullable = false, updatable = false)
	private boolean sinRespaldoNormativo = false;

	/** Por qué se agregó la sugerencia de la IA (V74). Solo con sugeridoPorIa; se puede corregir al editar. */
	@Column(name = "justificacion_aceptacion")
	private String justificacionAceptacion;

	/** La norma o el documento del diccionario del fragmento que inspiró la sugerencia (V74). */
	@Column(name = "fuente", length = 200, updatable = false)
	private String fuente;

	@Enumerated(EnumType.STRING)
	@Column(name = "estado", nullable = false, length = 20)
	private EstadoPregunta estado = EstadoPregunta.PENDIENTE;

	@Column(name = "motivo_rechazo")
	private String motivoRechazo;

	@Column(name = "revisado_por")
	private Long revisadoPor;

	@Column(name = "revisado_en")
	private OffsetDateTime revisadoEn;

	@Column(name = "creado_por", nullable = false, updatable = false)
	private Long creadoPor;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	public String getCicloNombre() {
		return ciclo == null ? null : ciclo.getNombre();
	}

	/** Vuelve a esperar la revisión: se borra la anterior, que era sobre otro texto. */
	public void volverAPendiente() {
		estado = EstadoPregunta.PENDIENTE;
		motivoRechazo = null;
		revisadoPor = null;
		revisadoEn = null;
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
