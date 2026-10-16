package bo.edu.ucb.saducb.modules.flujograma.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Aprobar o rechazar el flujograma de un ciclo (V63, P8). {@code evidenciaIds}: los flujogramas del ciclo que el revisor
 * tiene a la vista; si ya no son los vigentes, 409 «Flujograma desactualizado». {@code motivo}, obligatorio al rechazar.
 */
public record RevisarFlujogramaRequest(@NotNull List<Long> evidenciaIds, String motivo) {}
