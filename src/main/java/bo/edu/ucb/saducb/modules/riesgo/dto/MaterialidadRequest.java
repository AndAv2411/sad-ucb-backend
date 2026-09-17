package bo.edu.ucb.saducb.modules.riesgo.dto;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * {@code version}: la que devolvió el último GET/PUT. Si no coincide con la actual → 409 "Conflicto de edición" sin
 * escribir nada. {@code null} no compara (primer guardado, o cliente que no la conoce).
 */
public record MaterialidadRequest(
		boolean empresaPie,
		@Size(max = 60) String puntoReferencia,
		BigDecimal valorBase,
		BigDecimal rangoPieMin,
		BigDecimal rangoPieMax,
		BigDecimal porcentajeSeleccionado,
		BigDecimal valorRedondeado,
		BigDecimal porcentajeDesempeno,
		BigDecimal valorDesempenoRedondeado,
		OffsetDateTime version) {
}
