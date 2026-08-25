package bo.edu.ucb.saducb.modules.conocimiento.dto;

import jakarta.validation.constraints.NotBlank;

public record CompetidorDto(@NotBlank String razonSocial, short orden) {
}
