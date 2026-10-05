package bo.edu.ucb.saducb.modules.fase.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Marcar un apartado como completo (V46). La huella la calcula el frontend sobre el contenido del apartado; para el
 * backend es opaca: solo se guarda y se devuelve.
 */
public record MarcarApartadoRequest(
		@NotBlank @Pattern(regexp = "^[0-9a-f]{1,64}$", message = "tiene que ser hexadecimal, de hasta 64 caracteres")
				String huella) {
}
