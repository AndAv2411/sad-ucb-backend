package bo.edu.ucb.saducb.modules.nota.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * Una nota o tarea de una sub-fase (V49, B5 del Dr. Mendoza): de un miembro para otro, o para sí mismo. Solo la ven
 * quien la escribió y quien la recibe. Las reglas están en {@code NotaSubfaseService}.
 */
@Entity
@Table(name = "nota_subfase")
@Getter
@Setter
public class NotaSubfase {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	@Column(name = "autor_id", nullable = false, updatable = false)
	private Long autorId;

	/** Cambia al reasignar (V51); la nota sigue siendo privada entre quien la escribió y quien la tiene ahora. */
	@Column(name = "destinatario_id", nullable = false)
	private Long destinatarioId;

	@Column(name = "texto", nullable = false)
	private String texto;

	/** Opcional (decisión del autor, 2026-10-06). */
	@Column(name = "fecha_limite")
	private LocalDate fechaLimite;

	/** {@code null} = abierta. La marca quien la recibe. */
	@Column(name = "lista_en")
	private OffsetDateTime listaEn;

	/** Cuándo se mandó el recordatorio de «vence mañana» (V50); {@code null} si todavía no. */
	@Column(name = "recordada_antes_en")
	private OffsetDateTime recordadaAntesEn;

	/** Cuándo se mandó el de «vence hoy» (V50). */
	@Column(name = "recordada_dia_en")
	private OffsetDateTime recordadaDiaEn;

	@Column(name = "creada_en", nullable = false, updatable = false)
	private OffsetDateTime creadaEn;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (creadaEn == null) {
			creadaEn = OffsetDateTime.now();
		}
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
