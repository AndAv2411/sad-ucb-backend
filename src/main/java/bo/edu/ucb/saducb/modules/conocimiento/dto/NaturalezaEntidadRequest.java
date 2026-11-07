package bo.edu.ucb.saducb.modules.conocimiento.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Los tres campos son {@code TEXT}, así que el tope es de cordura (ver {@code Limites}).
 *
 * <p>{@code estructuraPropiedad} era {@code VARCHAR(60)} y dejó de serlo en la migración
 * {@code V16}: 60 caracteres no alcanzaban ni para una frase. Si alguien viene buscando el tope de
 * 60 que mencionan documentos viejos, ya no existe.
 *
 * <p>{@code entornoTi} y {@code partesRelacionadas} (V69, NIA 315 y 550): opcionales, también {@code TEXT}.
 */
public record NaturalezaEntidadRequest(
		@Size(max = MAX_TEXTO_LARGO) String actividadPrincipal,
		@Size(max = MAX_TEXTO_LARGO) String estructuraPropiedad,
		@Size(max = MAX_TEXTO_LARGO) String principalesClientes,
		@Size(max = MAX_TEXTO_LARGO) String entornoTi,
		@Size(max = MAX_TEXTO_LARGO) String partesRelacionadas,
		OffsetDateTime version) {
}
