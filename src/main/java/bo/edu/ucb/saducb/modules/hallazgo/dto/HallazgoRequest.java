package bo.edu.ucb.saducb.modules.hallazgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Los cinco campos son opcionales; cada uno con el tope de los textos libres (2026-10-01: antes sin límite).
 * {@code version} (V64): al editar, la del hallazgo que se leyó; si no coincide, 409 «Conflicto de edición». Al crear, o
 * en {@code null}, no se compara.
 */
public record HallazgoRequest(
		@Size(max = MAX_TEXTO_LARGO) String condicion,
		@Size(max = MAX_TEXTO_LARGO) String criterio,
		@Size(max = MAX_TEXTO_LARGO) String causa,
		@Size(max = MAX_TEXTO_LARGO) String efecto,
		@Size(max = MAX_TEXTO_LARGO) String recomendacion,
		OffsetDateTime version) {
}
