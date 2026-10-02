package bo.edu.ucb.saducb.modules.hallazgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
/** Los cinco campos son opcionales; cada uno con el tope de los textos libres (2026-10-01: antes sin límite). */
public record HallazgoRequest(
		@Size(max = MAX_TEXTO_LARGO) String condicion,
		@Size(max = MAX_TEXTO_LARGO) String criterio,
		@Size(max = MAX_TEXTO_LARGO) String causa,
		@Size(max = MAX_TEXTO_LARGO) String efecto,
		@Size(max = MAX_TEXTO_LARGO) String recomendacion) {
}
