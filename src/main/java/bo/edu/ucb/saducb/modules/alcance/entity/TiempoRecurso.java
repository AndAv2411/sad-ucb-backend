package bo.edu.ucb.saducb.modules.alcance.entity;

import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tiempo_recurso")
@Getter
@Setter
public class TiempoRecurso {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "presupuesto", precision = 12, scale = 2)
	private BigDecimal presupuesto;

	@Enumerated(EnumType.STRING)
	@Column(name = "moneda", length = 10)
	private Moneda moneda = Moneda.BOB;

	@Column(name = "fecha_inicio")
	private LocalDate fechaInicio;

	@Column(name = "fecha_fin")
	private LocalDate fechaFin;

	@Column(name = "fecha_trabajo_campo_inicio")
	private LocalDate fechaTrabajoCampoInicio;

	@Column(name = "fecha_trabajo_campo_fin")
	private LocalDate fechaTrabajoCampoFin;

	@Column(name = "fecha_reunion_cierre_gerencia")
	private LocalDate fechaReunionCierreGerencia;

	@Version
	@Column(name = "actualizado_en", nullable = false)
	private OffsetDateTime actualizadoEn;

	@PrePersist
	void alCrear() {
		if (actualizadoEn == null) {
			actualizadoEn = OffsetDateTime.now();
		}
	}
}
