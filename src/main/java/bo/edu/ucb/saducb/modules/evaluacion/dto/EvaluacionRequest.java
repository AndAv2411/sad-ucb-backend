package bo.edu.ucb.saducb.modules.evaluacion.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record EvaluacionRequest(
		@NotNull Long usuarioId,
		@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal nota,
		@Size(max = MAX_TEXTO_LARGO) String comentario) {
}
