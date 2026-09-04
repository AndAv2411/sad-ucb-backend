package bo.edu.ucb.saducb.modules.seguridad.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordSeguraValidator implements ConstraintValidator<PasswordSegura, String> {

	private static final int LARGO_MIN = 8;
	// 72, no 100: es el límite real de BCryptPasswordEncoder (bcrypt trunca/rechaza más de 72 bytes).
	// Máximo generoso igual — más que cualquier passphrase razonable — y evita que un input largo
	// termine en un 500 crudo (IllegalArgumentException) en vez de un 400 controlado.
	private static final int LARGO_MAX = 72;

	@Override
	public boolean isValid(String password, ConstraintValidatorContext context) {
		if (password == null) {
			return true; // la obligatoriedad la valida @NotBlank, no esta anotación
		}
		if (password.length() < LARGO_MIN || password.length() > LARGO_MAX) {
			return false;
		}
		boolean tieneLetra = password.chars().anyMatch(Character::isLetter);
		boolean tieneNumero = password.chars().anyMatch(Character::isDigit);
		return tieneLetra && tieneNumero;
	}
}
