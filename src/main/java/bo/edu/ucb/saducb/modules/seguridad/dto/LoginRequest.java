package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.common.Emails;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(@NotBlank String email, @NotBlank String password) {

	public LoginRequest {
		email = Emails.normalizar(email);
	}
}
