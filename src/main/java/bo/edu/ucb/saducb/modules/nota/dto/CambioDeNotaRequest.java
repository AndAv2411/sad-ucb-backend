package bo.edu.ucb.saducb.modules.nota.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Devolver o reasignar una tarea (V51).
 *
 * <p>Al devolver: {@code motivo} obligatorio; {@code destinatarioId} opcional (si viene y es otro, se devuelve y se
 * reasigna de una vez). Al reasignar: {@code destinatarioId} obligatorio; {@code motivo} opcional.
 *
 * <p>{@code version}: la de la nota que se leyó; si no coincide, 409 «Conflicto de edición».
 */
public record CambioDeNotaRequest(
		@Size(max = MAX_TEXTO_LARGO) String motivo, Long destinatarioId, OffsetDateTime version) {
}
