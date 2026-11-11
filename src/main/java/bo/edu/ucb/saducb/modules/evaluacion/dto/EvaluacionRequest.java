package bo.edu.ucb.saducb.modules.evaluacion.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Calificar a un miembro. Con {@code puntajes} (la rúbrica, V73), la nota es su suma y {@code nota} se ignora; sin
 * ellos, {@code nota} directa de 0 a 100, como antes. Uno de los dos es obligatorio.
 */
public record EvaluacionRequest(
		@NotNull Long usuarioId,
		@DecimalMin("0") @DecimalMax("100") BigDecimal nota,
		@Valid PuntajesRubrica puntajes,
		@Size(max = MAX_TEXTO_LARGO) String comentario) {
}
