package bo.edu.ucb.saducb.modules.cuestionario.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Las observaciones de un grupo del cuestionario al llenarlo (V62, P7). {@code cicloId} null: sin ciclo;
 * {@code seccionId} null: sin sección (la sección tiene que ser de ese ciclo). Un texto vacío las borra.
 *
 * <p>{@code version}: la que se leyó; si otro las cambió mientras tanto, 409 «Conflicto de edición». {@code null} no
 * compara (la primera vez).
 */
public record ObservacionCuestionarioRequest(
		Long cicloId, Long seccionId, @Size(max = MAX_TEXTO_LARGO) String texto, OffsetDateTime version) {
}
