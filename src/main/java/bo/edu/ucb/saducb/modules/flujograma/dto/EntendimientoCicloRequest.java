package bo.edu.ucb.saducb.modules.flujograma.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * El entendimiento de un ciclo en la 3.2 (V70, NIA 315): la narrativa del proceso y la prueba de recorrido, los dos
 * opcionales. {@code version}: la {@code entendimientoVersion} del ciclo que se leyó; si no coincide, 409 «Conflicto de
 * edición». {@code null} no compara (la primera vez).
 */
public record EntendimientoCicloRequest(
		@Size(max = MAX_TEXTO_LARGO) String narrativaProceso,
		@Size(max = MAX_TEXTO_LARGO) String pruebaRecorrido,
		OffsetDateTime version) {}
