package bo.edu.ucb.saducb.modules.cuestionario.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_CATEGORIA_BANCO;
import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Varias preguntas de una vez (V57): lo que el administrador cargó de un .txt o un .csv, o pegó, después de revisar la
 * vista previa. Cada una con su categoría (un .csv trae varias). Las que ya están en su categoría se saltan.
 */
public record BancoPreguntaLoteRequest(@NotEmpty @Size(max = 500) List<@Valid @NotNull Item> preguntas) {

	public record Item(
			@NotBlank @Size(max = MAX_CATEGORIA_BANCO) String categoria, @NotBlank @Size(max = MAX_TEXTO_LARGO) String texto) {
	}
}
