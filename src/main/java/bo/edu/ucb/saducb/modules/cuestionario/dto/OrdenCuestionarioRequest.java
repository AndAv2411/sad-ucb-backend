package bo.edu.ucb.saducb.modules.cuestionario.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * El orden completo de un ciclo del cuestionario de la 3.1 (V61, P3 y P4): sus secciones en orden, y todas sus
 * preguntas en orden, cada una con su sección (null: sin sección). Tiene que ser exactamente lo que el ciclo tiene
 * ahora; si alguien agregó o quitó algo mientras tanto, 409 «Orden desactualizado» y el cliente vuelve a cargar.
 *
 * <p>{@code cicloId}: el ciclo, o null para las preguntas sin ciclo.
 */
public record OrdenCuestionarioRequest(
		Long cicloId,
		@NotNull List<@NotNull Long> secciones,
		@NotNull @Valid List<@NotNull Item> preguntas) {

	public record Item(@NotNull Long id, Long seccionId) {
	}
}
