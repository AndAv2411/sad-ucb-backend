package bo.edu.ucb.saducb.modules.cuestionario.entity;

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
 * Una sección del cuestionario de la 3.1, dentro de un ciclo (V61, pedido P4 de la presentación del 2026-10-13): agrupa
 * preguntas y tiene su propio orden. Con {@code cicloId} null, es una sección de las preguntas sin ciclo. Borrarla deja
 * sus preguntas sin sección (la base lo hace con {@code ON DELETE SET NULL}). Las reglas están en
 * {@code CuestionarioSeccionService}.
 */
@Entity
@Table(name = "cuestionario_seccion")
@Getter
@Setter
public class CuestionarioSeccion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, updatable = false)
	private Long faseId;

	@Column(name = "ciclo_id", updatable = false)
	private Long cicloId;

	@Column(name = "nombre", nullable = false, length = 200)
	private String nombre;

	/** Posición dentro del ciclo; la reescribe el reordenamiento sin tocar la versión. */
	@Column(name = "orden", nullable = false)
	private int orden;

	@Column(name = "creado_por", nullable = false, updatable = false)
	private Long creadoPor;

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
