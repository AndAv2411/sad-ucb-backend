package bo.edu.ucb.saducb.modules.riesgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import bo.edu.ucb.saducb.modules.riesgo.entity.RespuestaFactor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Guardar la evaluación de los factores de riesgo de fraude de la 4.3 (V72). {@code respuestas}: la de cada factor
 * respondido, por su código del catálogo; un código desconocido o repetido da 400 y uno sin respuesta se descarta.
 * {@code version}: la que devolvió el último GET o PUT; si no coincide → 409 «Conflicto de edición». {@code null} no
 * compara.
 */
public record EvaluacionFraudeRequest(
		@NotNull @Valid List<Respuesta> respuestas,
		@Size(max = MAX_TEXTO_LARGO) String conclusion,
		OffsetDateTime version) {

	public record Respuesta(
			@NotBlank String codigo,
			RespuestaFactor respuesta,
			@Size(max = MAX_TEXTO_LARGO) String observacion) {
	}
}
