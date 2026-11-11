package bo.edu.ucb.saducb.modules.evaluacion.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "evaluacion")
@Getter
@Setter
public class Evaluacion {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "proyecto_id", nullable = false)
	private Long proyectoId;

	@Column(name = "usuario_id", nullable = false)
	private Long usuarioId;

	@Column(name = "evaluado_por", nullable = false)
	private Long evaluadoPor;

	@Column(name = "nota", precision = 5, scale = 2)
	private BigDecimal nota;

	/** V73: los cuatro criterios de la rúbrica, de 0 a 25; null en una evaluación con la nota directa. */
	@Column(name = "puntaje_conocimiento", precision = 4, scale = 2)
	private BigDecimal puntajeConocimiento;

	@Column(name = "puntaje_papeles", precision = 4, scale = 2)
	private BigDecimal puntajePapeles;

	@Column(name = "puntaje_equipo", precision = 4, scale = 2)
	private BigDecimal puntajeEquipo;

	@Column(name = "puntaje_plazos", precision = 4, scale = 2)
	private BigDecimal puntajePlazos;

	@Column(name = "comentario")
	private String comentario;

	@Column(name = "creado_en", nullable = false, updatable = false)
	private OffsetDateTime creadoEn;

	@PrePersist
	void alCrear() {
		if (creadoEn == null) {
			creadoEn = OffsetDateTime.now();
		}
	}
}
