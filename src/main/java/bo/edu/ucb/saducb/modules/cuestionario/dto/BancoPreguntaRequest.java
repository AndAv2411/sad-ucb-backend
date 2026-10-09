package bo.edu.ucb.saducb.modules.cuestionario.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_CATEGORIA_BANCO;
import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Crear o editar una pregunta del banco (V57, solo el administrador). {@code version}: solo al editar; si no coincide,
 * 409 «Conflicto de edición».
 */
public record BancoPreguntaRequest(
		@NotBlank @Size(max = MAX_CATEGORIA_BANCO) String categoria,
		@NotBlank @Size(max = MAX_TEXTO_LARGO) String texto,
		OffsetDateTime version) {
}
