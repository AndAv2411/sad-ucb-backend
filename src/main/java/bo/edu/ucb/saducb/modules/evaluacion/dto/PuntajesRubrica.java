package bo.edu.ucb.saducb.modules.evaluacion.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * La rúbrica de evaluación del equipo (V73, aprobada por el Dr. Mendoza el 2026-11-11): cuatro criterios de 0 a 25 y
 * la nota es la suma.
 * <ul>
 *   <li>{@code conocimiento}: conocimiento técnico y aplicación de las NIA;</li>
 *   <li>{@code papeles}: calidad y orden de los papeles de trabajo;</li>
 *   <li>{@code equipo}: trabajo en equipo y comunicación;</li>
 *   <li>{@code plazos}: cumplimiento de plazos y atención a las observaciones.</li>
 * </ul>
 */
public record PuntajesRubrica(
		@NotNull @DecimalMin("0") @DecimalMax("25") BigDecimal conocimiento,
		@NotNull @DecimalMin("0") @DecimalMax("25") BigDecimal papeles,
		@NotNull @DecimalMin("0") @DecimalMax("25") BigDecimal equipo,
		@NotNull @DecimalMin("0") @DecimalMax("25") BigDecimal plazos) {

	public static final BigDecimal MAXIMO_POR_CRITERIO = new BigDecimal("25");

	public BigDecimal total() {
		return conocimiento.add(papeles).add(equipo).add(plazos);
	}
}
