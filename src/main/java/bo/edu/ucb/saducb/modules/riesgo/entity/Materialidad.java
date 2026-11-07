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

	// Fracción decimal (0.015 = 1,5 %), no puntos porcentuales — de ahí scale = 4: con scale = 2
	// solo se pueden representar porcentajes enteros (1,5 % se truncaría a 2 %).
	@Column(name = "porcentaje_seleccionado", precision = 5, scale = 4)
	private BigDecimal porcentajeSeleccionado;

	@Column(name = "materialidad_criterio_min", precision = 14, scale = 2)
	private BigDecimal materialidadCriterioMin;

	@Column(name = "materialidad_criterio_max", precision = 14, scale = 2)
	private BigDecimal materialidadCriterioMax;

	@Column(name = "valor_calculado", precision = 14, scale = 2)
	private BigDecimal valorCalculado;

	@Column(name = "valor_redondeado", precision = 14, scale = 2)
	private BigDecimal valorRedondeado;

	// Misma razón que porcentajeSeleccionado: fracción decimal, no puntos porcentuales.
	@Column(name = "base_materialidad_especifica", precision = 16, scale = 2)
	private BigDecimal baseMaterialidadEspecifica;

	@Column(name = "rango_desempeno_min", precision = 5, scale = 2)
	private BigDecimal rangoDesempenoMin;

	@Column(name = "rango_desempeno_max", precision = 5, scale = 2)
	private BigDecimal rangoDesempenoMax;

	@Column(name = "porcentaje_desempeno", precision = 5, scale = 4)
	private BigDecimal porcentajeDesempeno;

	@Column(name = "valor_desempeno_calculado", precision = 14, scale = 2)
	private BigDecimal valorDesempenoCalculado;

	@Column(name = "valor_desempeno_redondeado", precision = 14, scale = 2)
	private BigDecimal valorDesempenoRedondeado;

	/** Un dato que escribe el auditor junto a la materialidad global (V35). No entra en ningún cálculo. */
	@Column(name = "resultado_normalizado", precision = 14, scale = 2)
	private BigDecimal resultadoNormalizado;

	/** Lo mismo, junto a la materialidad de desempeño. */
	@Column(name = "resultado_normalizado_desempeno", precision = 14, scale = 2)
	private BigDecimal resultadoNormalizadoDesempeno;

	/** V68 (NIA 320): por qué ese punto de referencia y ese porcentaje. */
	@Column(name = "justificacion")
	private String justificacion;

	/** V68 (NIA 450): fracción de la materialidad global (0,05 = 5 %), entre 1 % y 5 %. */
	@Column(name = "porcentaje_insignificante", precision = 5, scale = 4)
	private BigDecimal porcentajeInsignificante;

	/** V68: el umbral de errores claramente insignificantes, calculado al guardar. */
	@Column(name = "valor_insignificante", precision = 14, scale = 2)
	private BigDecimal valorInsignificante;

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
