package bo.edu.ucb.saducb.modules.asunto.entity;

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
 * Un asunto clave de auditoría de la sub-fase 5.1 (V53, B7 del Dr. Mendoza): un título y tres campos, como lo
 * definieron los docentes, y desde V56 la fuente y la procedencia de la IA. Mismo patrón de versión que
 * {@code ProcedimientoAuditoria}.
 */
@Entity
@Table(name = "asunto_clave")
@Getter
@Setter
public class AsuntoClave {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	@Column(name = "titulo", nullable = false, length = 200)
	private String titulo;

	/** Lo que hace la empresa. */
	@Column(name = "practica_empresa")
	private String practicaEmpresa;

	/** Lo que dice la norma. */
	@Column(name = "criterio_normativo")
	private String criterioNormativo;

	/** Lo que hace el auditor. */
	@Column(name = "respuesta_auditor")
	private String respuestaAuditor;

	/** La norma o el documento del diccionario que lo respalda (V56). */
	@Column(name = "fuente", length = 200)
	private String fuente;

	/** Aceptado de una sugerencia de la IA (V56). Procedencia: se fija al crear y no cambia al editar. */
	@Column(name = "sugerido_por_ia", nullable = false)
	private boolean sugeridoPorIa = false;

	/** La sugerencia aceptada no traía una fuente de la base de conocimientos (V56). Solo con sugeridoPorIa. */
	@Column(name = "sin_respaldo_normativo", nullable = false)
	private boolean sinRespaldoNormativo = false;

	/** Por qué se aceptó la sugerencia de la IA (V56). Solo con sugeridoPorIa. */
	@Column(name = "justificacion_aceptacion")
	private String justificacionAceptacion;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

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
