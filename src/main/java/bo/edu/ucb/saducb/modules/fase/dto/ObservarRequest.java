package bo.edu.ucb.saducb.modules.fase.dto;

import jakarta.validation.constraints.NotBlank;

public record ObservarRequest(@NotBlank String comentario) {
}
