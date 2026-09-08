package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.modules.seguridad.validation.PasswordSegura;
import jakarta.validation.constraints.NotBlank;

public record CambiarPasswordRequest(@NotBlank String passwordActual, @NotBlank @PasswordSegura String passwordNueva) {
}
