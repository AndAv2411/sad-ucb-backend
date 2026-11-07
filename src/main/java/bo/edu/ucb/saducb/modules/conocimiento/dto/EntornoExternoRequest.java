package bo.edu.ucb.saducb.modules.conocimiento.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Los cinco campos de relato son columnas {@code TEXT}: el {@code @Size} es un tope de cordura, no
 * del esquema (ver {@code Limites}).
 *
 * <p>El {@code @Valid} sobre {@code competidores} <b>no es decorativo</b>: sin él, Bean Validation
 * no baja a {@link CompetidorDto} y las anotaciones de ese record no se evalúan nunca. Faltaba
 * hasta el 2026-09-21, y por eso su {@code @NotBlank} llevaba desde el baseline sin correr — se
 * podía guardar un competidor sin nombre.
 */
public record EntornoExternoRequest(
		@Size(max = MAX_TEXTO_LARGO) String sectorEconomico,
		@Size(max = MAX_TEXTO_LARGO) String marcoRegulatorio,
		@Size(max = MAX_TEXTO_LARGO) String marcoNormativo,
		@Size(max = MAX_TEXTO_LARGO) String factoresEconomicosActuales,
		@Size(max = MAX_TEXTO_LARGO) String objetivosEstrategias,
		/** V69 (NIA 250): opcional. */
		@Size(max = MAX_TEXTO_LARGO) String cumplimientoLeyes,
		@Valid List<CompetidorDto> competidores,
		OffsetDateTime version) {
}
