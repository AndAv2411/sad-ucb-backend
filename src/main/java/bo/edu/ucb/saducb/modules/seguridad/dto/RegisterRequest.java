package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.common.Emails;
import bo.edu.ucb.saducb.modules.seguridad.validation.PasswordSegura;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Size(max = 150) String nombre,
		@NotBlank @Email @Size(max = 150) String email,
		@NotBlank @PasswordSegura String password) {

	public RegisterRequest {
		email = Emails.normalizar(email);
	}
}
