package bo.edu.ucb.saducb.modules.fase.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ObservarRequest(@NotBlank @Size(max = MAX_TEXTO_LARGO) String comentario) {
}
