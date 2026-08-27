package bo.edu.ucb.saducb.modules.riesgo.dto;

import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MaterialidadRequest(
		boolean empresaPie,
		@Size(max = 60) String puntoReferencia,
		BigDecimal valorBase,
		BigDecimal rangoPieMin,
		BigDecimal rangoPieMax,
		BigDecimal porcentajeSeleccionado,
		BigDecimal valorRedondeado,
		BigDecimal porcentajeDesempeno,
		BigDecimal valorDesempenoRedondeado) {
}
