package bo.edu.ucb.saducb.modules.programa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/** Un procedimiento del programa de auditoría (sub-fase 5.1, V33). Mismo patrón de versión que {@code Riesgo}. */
@Entity
@Table(name = "procedimiento_auditoria")
@Getter
@Setter
public class ProcedimientoAuditoria {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false)
	private Long faseId;

	/** El riesgo de 4.3 al que responde. Opcional: hay procedimientos generales que no responden a uno solo. */
	@Column(name = "riesgo_id")
	private Long riesgoId;

	@Column(name = "ciclo_id")
	private Long cicloId;

	@Column(name = "procedimiento", nullable = false)
	private String procedimiento;

	@Enumerated(EnumType.STRING)
	@Column(name = "asercion", length = 30)
	private Asercion asercion;

	@Column(name = "responsable_id")
	private Long responsableId;

	@Column(name = "referencia_papel_trabajo", length = 20)
	private String referenciaPapelTrabajo;

	@Column(name = "referencia_nia", length = 50)
	private String referenciaNia;

	@Column(name = "sugerido_por_ia", nullable = false)
	private boolean sugeridoPorIa = false;

	/** Por qué se aceptó la sugerencia de la IA. Solo con sugeridoPorIa (ver JustificacionAceptacion). */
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
