package bo.edu.ucb.saducb.modules.cuestionario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Crear o renombrar una sección del cuestionario de la 3.1 (V61, P4).
 *
 * <p>{@code cicloId}: solo cuenta al crear; un ciclo del proyecto, o null para una sección de las preguntas sin ciclo.
 *
 * <p>{@code version}: solo cuenta al renombrar; si no coincide, 409 «Conflicto de edición». {@code null} no compara.
 */
public record SeccionCuestionarioRequest(
		Long cicloId, @NotBlank @Size(max = 200) String nombre, OffsetDateTime version) {
}
