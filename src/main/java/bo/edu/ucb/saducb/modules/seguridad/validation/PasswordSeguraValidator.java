package bo.edu.ucb.saducb.modules.seguridad.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class PasswordSeguraValidator implements ConstraintValidator<PasswordSegura, String> {

	private static final int LARGO_MIN_CARACTERES = 8;
	// 72 BYTES UTF-8, no caracteres: es el límite real de BCryptPasswordEncoder (bcrypt trunca/
	// rechaza más de 72 bytes), y bytes UTF-8 no es lo mismo que password.length() (caracteres
	// UTF-16) para cualquier caracter fuera de ASCII — una contraseña con tildes puede tener menos
	// caracteres que bytes (ej. 71 "á" + 1 dígito = 72 caracteres pero 143 bytes, porque cada "á"
	// ocupa 2 bytes en UTF-8). Contar caracteres acá dejaba pasar contraseñas que igual reventaban
	// después en el encoder con un 500 crudo (IllegalArgumentException) — exactamente el caso que
	// esta anotación existe para evitar.
	private static final int LARGO_MAX_BYTES_UTF8 = 72;

	@Override
	public boolean isValid(String password, ConstraintValidatorContext context) {
		if (password == null) {
			return true; // la obligatoriedad la valida @NotBlank, no esta anotación
		}
		if (password.length() < LARGO_MIN_CARACTERES) {
			return false;
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > LARGO_MAX_BYTES_UTF8) {
			return false;
		}
		boolean tieneLetra = password.chars().anyMatch(Character::isLetter);
		boolean tieneNumero = password.chars().anyMatch(Character::isDigit);
		return tieneLetra && tieneNumero;
	}
}
