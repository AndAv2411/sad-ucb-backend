package bo.edu.ucb.saducb.modules.invitacion.dto;

import bo.edu.ucb.saducb.common.Emails;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InvitacionRequest(@NotBlank @Email String email, @NotNull RolProyecto rol) {

	public InvitacionRequest {
		email = Emails.normalizar(email);
	}
}
