package bo.edu.ucb.saducb.shared.ia;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * sad-ucb.ia.* — ver application.yaml.
 *
 * <p>{@code token} (2026-11-30, hallazgo #1 de la revisión de la IA): el secreto compartido con el servicio de IA,
 * que lo exige en todo salvo {@code /health}. Vacío, no se manda (desarrollo local, con la IA en 127.0.0.1).
 */
@ConfigurationProperties("sad-ucb.ia")
public record IaProperties(
		String url,
		@DefaultValue("5s") Duration timeoutConexion,
		@DefaultValue("5m") Duration timeoutRespuesta,
		String token) {

	/** Sin URL no hay servicio al que llamar: la IA queda deshabilitada. */
	public boolean configurada() {
		return url != null && !url.isBlank();
	}

	public boolean conToken() {
		return token != null && !token.isBlank();
	}

	/** Sin el token: el de un record lo imprimiría entero en cualquier log que vuelque la configuración. */
	@Override
	public String toString() {
		return "IaProperties[url=" + url + ", timeoutConexion=" + timeoutConexion + ", timeoutRespuesta="
				+ timeoutRespuesta + ", token=" + (conToken() ? "(configurado)" : "(vacío)") + "]";
	}
}
