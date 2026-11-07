package bo.edu.ucb.saducb.modules.flujograma.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Aprobar o rechazar el flujograma de un ciclo (V63, P8). {@code evidenciaIds}: los flujogramas del ciclo que el revisor
 * tiene a la vista; si ya no son los vigentes, 409 «Flujograma desactualizado». {@code motivo}, obligatorio al rechazar.
 * {@code entendimientoVersion} (V70): la del entendimiento del ciclo que tiene a la vista; si se mandó y ya no es la
 * vigente, también 409. {@code null} no compara.
 */
public record RevisarFlujogramaRequest(
		@NotNull List<Long> evidenciaIds, String motivo, OffsetDateTime entendimientoVersion) {}
