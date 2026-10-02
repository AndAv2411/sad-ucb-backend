package bo.edu.ucb.saducb.modules.alcance.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Los cuatro campos de relato son {@code TEXT}: tope de cordura, no del esquema (ver {@code Limites}).
 *
 * <p>El {@code @Valid} sobre {@code equipo} hace que las anotaciones de {@link MiembroEquipoDto} se
 * evalúen. Sin él no se evaluaba ninguna — ver la nota de {@code EntornoExternoRequest}.
 */
public record AlcanceObjetivoRequest(
		@Size(max = MAX_TEXTO_LARGO) String objetivoPrincipal,
		@Size(max = MAX_TEXTO_LARGO) String objetivosEspecificos,
		@Size(max = MAX_TEXTO_LARGO) String alcanceTrabajo,
		@Size(max = MAX_TEXTO_LARGO) String enfoqueAuditoria,
		@Valid List<MiembroEquipoDto> equipo,
		OffsetDateTime version) {
}
