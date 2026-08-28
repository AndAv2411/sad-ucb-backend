package bo.edu.ucb.saducb.modules.muestreo.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Reemplazo completo del conjunto de partidas específicas: los ids listados quedan seleccionados, el resto no. */
public record PartidasEspecificasRequest(@NotNull List<Long> poblacionElementoIds) {
}
