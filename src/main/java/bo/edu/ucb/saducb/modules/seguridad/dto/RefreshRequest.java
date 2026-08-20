package bo.edu.ucb.saducb.modules.seguridad.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(@NotBlank String refreshToken) {
}
