package bo.edu.ucb.saducb.modules.evaluacion.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record EvaluacionRequest(
		@NotNull Long usuarioId,
		@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal nota,
		String comentario) {
}
