package bo.edu.ucb.saducb.modules.cuestionario.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Aprobar o rechazar una pregunta.
 *
 * <p>{@code version}: la de la pregunta que se leyó. Es obligatoria en la práctica para no aprobar un texto que otro
 * cambió un segundo antes sin verlo; si no coincide, 409 «Conflicto de edición». {@code null} no compara.
 *
 * <p>{@code motivo}: obligatorio al rechazar (al aprobar se ignora).
 */
public record RevisarPreguntaRequest(@Size(max = MAX_TEXTO_LARGO) String motivo, OffsetDateTime version) {
}
