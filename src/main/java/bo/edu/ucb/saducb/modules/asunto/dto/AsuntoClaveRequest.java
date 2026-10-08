package bo.edu.ucb.saducb.modules.asunto.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;
import static bo.edu.ucb.saducb.common.Limites.MAX_TITULO_ASUNTO_CLAVE;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Alta y edición de un asunto clave (5.1, V53). Solo el título es obligatorio; los tres campos se completan de a poco.
 *
 * <p>{@code version}: solo al editar, la que se leyó; si no coincide, 409 «Conflicto de edición».
 */
public record AsuntoClaveRequest(
		@NotBlank @Size(max = MAX_TITULO_ASUNTO_CLAVE) String titulo,
		@Size(max = MAX_TEXTO_LARGO) String practicaEmpresa,
		@Size(max = MAX_TEXTO_LARGO) String criterioNormativo,
		@Size(max = MAX_TEXTO_LARGO) String respuestaAuditor,
		OffsetDateTime version) {
}
