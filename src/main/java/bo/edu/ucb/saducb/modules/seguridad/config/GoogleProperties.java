package bo.edu.ucb.saducb.modules.seguridad.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** sad-ucb.google.* — ver application.yaml. */
@ConfigurationProperties("sad-ucb.google")
public record GoogleProperties(
		String clientId,
		@DefaultValue List<String> dominiosPermitidos,
		@DefaultValue("https://www.googleapis.com/oauth2/v3/certs") String jwksUri) {

	/** Sin Client ID no hay contra qué comprobar la audiencia del token: el login con Google queda deshabilitado. */
	public boolean configurado() {
		return clientId != null && !clientId.isBlank();
	}

	/** Sin dominios configurados entra cualquier cuenta de Google (decisión del 2026-09-30). */
	public boolean dominioPermitido(String email) {
		return ListaDeDominios.admite(dominiosPermitidos, email);
	}
}
