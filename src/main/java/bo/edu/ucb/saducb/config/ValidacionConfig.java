package bo.edu.ucb.saducb.config;

import jakarta.validation.MessageInterpolator;
import java.util.Locale;
import org.hibernate.validator.messageinterpolation.ResourceBundleMessageInterpolator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * Fija en español los mensajes de Bean Validation, sin importar el idioma de quien llama.
 *
 * <p><b>El problema que resuelve.</b> Hibernate Validator traduce sus mensajes según el idioma del
 * pedido, y Spring toma ese idioma del header {@code Accept-Language} del navegador. Sin esta
 * configuración, la misma petición devolvía:
 *
 * <pre>
 * sin Accept-Language  → "el tamaño debe estar entre 0 y 200"
 * Accept-Language: en  → "size must be between 0 and 200"
 * </pre>
 *
 * <p>O sea que a quien tuviera el navegador en inglés le llegaban mensajes en inglés dentro de una
 * interfaz que está entera en español — el frontend muestra el {@code detail} del ProblemDetail tal
 * cual, sin reescribirlo. Es exactamente lo que prohíbe la convención de idioma de la API
 * (HANDOFF.md §15): el idioma es una propiedad del sistema, no de quien lo consulta.
 *
 * <p>Pasaba desapercibido porque en una máquina de desarrollo configurada en español todo se veía
 * bien: el navegador manda su idioma solo a veces, y el respaldo es el idioma de la JVM. En Cloud
 * Run, que arranca en inglés, el respaldo habría sido el inglés.
 *
 * <p>Se corrige en un solo lugar y no anotación por anotación a propósito: así también quedan
 * cubiertas las restricciones que se agreguen después, sin que nadie tenga que acordarse.
 */
@Configuration
public class ValidacionConfig {

	private static final Locale ESPANOL = Locale.forLanguageTag("es");

	@Bean
	public LocalValidatorFactoryBean defaultValidator() {
		LocalValidatorFactoryBean validador = new LocalValidatorFactoryBean();
		validador.setMessageInterpolator(new InterpoladorEnEspanol());
		return validador;
	}

	/** Delega en el interpolador normal, pero ignorando el idioma que le pasen. */
	private static final class InterpoladorEnEspanol implements MessageInterpolator {

		private final MessageInterpolator delegado = new ResourceBundleMessageInterpolator();

		@Override
		public String interpolate(String plantilla, Context contexto) {
			return delegado.interpolate(plantilla, contexto, ESPANOL);
		}

		@Override
		public String interpolate(String plantilla, Context contexto, Locale ignorado) {
			return delegado.interpolate(plantilla, contexto, ESPANOL);
		}
	}
}
