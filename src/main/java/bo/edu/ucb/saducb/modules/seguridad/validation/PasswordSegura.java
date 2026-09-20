package bo.edu.ucb.saducb.modules.seguridad.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Política de contraseña real (más allá de un simple largo mínimo): 8 caracteres como mínimo, 72
 * bytes UTF-8 como máximo — el límite real de bcrypt, no un conteo de caracteres, ver
 * {@link PasswordSeguraValidator} — y al menos una letra y al menos un número. Sin mayúsculas ni
 * símbolos obligatorios a propósito — NIST 800-63B recomienda priorizar el largo sobre reglas de
 * composición rígidas, que empujan a contraseñas predecibles del tipo "Password1!". Solo aplica
 * donde se fija una contraseña nueva (registro, alta por ADMINISTRADOR, y un futuro cambio de
 * contraseña) — nunca en el login, que solo compara contra el hash guardado, sin importar si esa
 * contraseña cumpliría la regla hoy.
 *
 * <p>{@code null} se considera válido a propósito: la obligatoriedad del campo es responsabilidad
 * de {@code @NotBlank}, no de esta anotación (evita el mismo campo reportando dos errores a la vez
 * cuando llega vacío).
 */
@Documented
@Constraint(validatedBy = PasswordSeguraValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface PasswordSegura {

	String message() default "La contraseña debe tener entre 8 y 72 caracteres e incluir al menos una letra y un número.";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};
}
