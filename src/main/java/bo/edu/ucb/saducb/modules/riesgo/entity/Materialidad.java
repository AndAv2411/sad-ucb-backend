package bo.edu.ucb.saducb.modules.riesgo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "materialidad")
@Getter
@Setter
public class Materialidad {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "fase_id", nullable = false, unique = true)
	private Long faseId;

	@Column(name = "empresa_pie", nullable = false)
	private boolean empresaPie = false;

	@Column(name = "punto_referencia", length = 60)
	private String puntoReferencia;

	@Column(name = "valor_base", precision = 14, scale = 2)
	private BigDecimal valorBase;

	@Column(name = "rango_pie_min", precision = 5, scale = 2)
	private BigDecimal rangoPieMin;

	@Column(name = "rango_pie_max", precision = 5, scale = 2)
	private BigDecimal rangoPieMax;

	@Column(name = "porcentaje_seleccionado", precision = 5, scale = 2)
	private BigDecimal porcentajeSeleccionado;

	@Column(name = "materialidad_criterio_min", precision = 14, scale = 2)
	private BigDecimal materialidadCriterioMin;

	@Column(name = "materialidad_criterio_max", precision = 14, scale = 2)
	private BigDecimal materialidadCriterioMax;

	@Column(name = "valor_calculado", precision = 14, scale = 2)
	private BigDecimal valorCalculado;

	@Column(name = "valor_redondeado", precision = 14, scale = 2)
	private BigDecimal valorRedondeado;

	@Column(name = "porcentaje_desempeno", precision = 5, scale = 2)
	private BigDecimal porcentajeDesempeno;

	@Column(name = "valor_desempeno_calculado", precision = 14, scale = 2)
	private BigDecimal valorDesempenoCalculado;

	@Column(name = "valor_desempeno_redondeado", precision = 14, scale = 2)
	private BigDecimal valorDesempenoRedondeado;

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
