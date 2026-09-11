package bo.edu.ucb.saducb.shared.ia;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** sad-ucb.ia.* — ver application.yaml. */
@ConfigurationProperties("sad-ucb.ia")
public record IaProperties(
		String url,
		@DefaultValue("5s") Duration timeoutConexion,
		@DefaultValue("5m") Duration timeoutRespuesta) {

	/** Sin URL no hay servicio al que llamar: la IA queda deshabilitada. */
	public boolean configurada() {
		return url != null && !url.isBlank();
	}
}
