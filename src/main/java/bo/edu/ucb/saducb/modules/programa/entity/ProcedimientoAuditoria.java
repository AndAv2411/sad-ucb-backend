package bo.edu.ucb.saducb.modules.programa.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/** Un procedimiento del programa de auditoría (sub-fase 5.3, V33). Mismo patrón de versión que {@code Riesgo}. */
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

	/** El ciclo o la cuenta, uno de los dos (V52): la base impide los dos a la vez y el servicio exige uno. */
	@Column(name = "ciclo_id")
	private Long cicloId;

	/** La cuenta que examina, como texto libre (V52), cuando el procedimiento no va en un ciclo. */
	@Column(name = "cuenta", length = 200)
	private String cuenta;

	@Column(name = "procedimiento", nullable = false)
	private String procedimiento;

	/** Las aserciones que prueba: un procedimiento puede cubrir más de una (V35). */
	@ElementCollection(fetch = FetchType.EAGER, targetClass = Asercion.class)
	@CollectionTable(name = "procedimiento_asercion", joinColumns = @JoinColumn(name = "procedimiento_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "asercion", length = 30, nullable = false)
	private Set<Asercion> aserciones = EnumSet.noneOf(Asercion.class);

	/**
	 * Quién lo ejecuta, como texto ("Luis Quispe · Auditor junior"): normalmente alguien del equipo del encargo de 2.1,
	 * que puede no tener cuenta en el sistema (V34).
	 */
	@Column(name = "responsable", length = 260)
	private String responsable;

	@Column(name = "referencia_papel_trabajo", length = 20)
	private String referenciaPapelTrabajo;

	@Column(name = "referencia_nia", length = 200)
	private String referenciaNia;

	@Column(name = "sugerido_por_ia", nullable = false)
	private boolean sugeridoPorIa = false;

	/** Como en {@code Riesgo} (V54): aceptado de una sugerencia sin respaldo normativo. Solo se fija al crear. */
	@Column(name = "sin_respaldo_normativo", nullable = false)
	private boolean sinRespaldoNormativo = false;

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
