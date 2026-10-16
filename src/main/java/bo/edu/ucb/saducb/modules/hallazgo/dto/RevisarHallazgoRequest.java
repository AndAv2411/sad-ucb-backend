package bo.edu.ucb.saducb.modules.hallazgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Aceptar o rechazar un hallazgo (V64, P5). {@code version}: la del hallazgo que se leyó, obligatoria para no aceptar un
 * texto que otro cambió sin verlo (409 «Conflicto de edición» si no coincide). {@code motivo}: obligatorio al rechazar.
 */
public record RevisarHallazgoRequest(@Size(max = MAX_TEXTO_LARGO) String motivo, @NotNull OffsetDateTime version) {
}
