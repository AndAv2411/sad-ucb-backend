package bo.edu.ucb.saducb.modules.nota.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Escribir o editar una nota de una sub-fase.
 *
 * <p>{@code destinatarioId}: solo cuenta al crear; un miembro del proyecto, o uno mismo. Al editar se ignora: la nota no
 * cambia de destinatario.
 *
 * <p>{@code fechaLimite}: opcional, dentro de las fechas razonables del sistema y de hoy en adelante (2026-10-13); al
 * editar se puede conservar la que ya tenía, aunque haya pasado.
 *
 * <p>{@code version}: solo cuenta al editar, como en el resto: si no coincide, 409 «Conflicto de edición».
 */
public record NotaRequest(
		Long destinatarioId,
		@NotBlank @Size(max = MAX_TEXTO_LARGO) String texto,
		LocalDate fechaLimite,
		OffsetDateTime version) {
}
