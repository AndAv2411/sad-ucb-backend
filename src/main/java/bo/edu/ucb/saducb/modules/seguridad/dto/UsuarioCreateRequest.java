package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioCreateRequest(
		@NotBlank @Size(max = 150) String nombre,
		@NotBlank @Email @Size(max = 150) String email,
		@NotBlank @Size(min = 8, max = 100) String password,
		@NotNull RolSistema rolSistema) {
}
