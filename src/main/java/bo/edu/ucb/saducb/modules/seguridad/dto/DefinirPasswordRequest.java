package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.modules.seguridad.validation.PasswordSegura;
import jakarta.validation.constraints.NotBlank;

/**
 * Definir una contraseña en una cuenta que solo entra con Google.
 *
 * @param credential un ID token recién emitido de la misma cuenta de Google: reemplaza a la "contraseña actual"
 */
public record DefinirPasswordRequest(@NotBlank String credential, @NotBlank @PasswordSegura String passwordNueva) {
}
