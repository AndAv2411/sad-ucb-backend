package bo.edu.ucb.saducb.modules.seguridad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Crear la cuenta después de que {@code POST /auth/google} respondió "Cuenta no registrada" y la persona confirmó.
 *
 * @param credential el mismo ID token (dura una hora): no hace falta guardar nada entre las dos llamadas
 * @param nombre el que confirmó en pantalla; vacío = el de Google
 */
public record GoogleRegistroRequest(@NotBlank String credential, @Size(max = 150) String nombre) {
}
