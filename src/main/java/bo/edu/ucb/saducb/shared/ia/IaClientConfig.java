package bo.edu.ucb.saducb.shared.ia;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Elige el cliente de IA según haya o no URL configurada. No se usa @ConditionalOnProperty como en storage
 * porque la propiedad siempre existe (application.yaml la define vacía por defecto) y esa condición la
 * daría por activa aunque esté en blanco.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IaProperties.class)
public class IaClientConfig {

	private static final Logger log = LoggerFactory.getLogger(IaClientConfig.class);

	@Bean
	IaClient iaClient(IaProperties propiedades) {
		if (!propiedades.configurada()) {
			log.info("sad-ucb.ia.url está vacía: la IA queda deshabilitada y sus endpoints responden 503");
			return new IaNoConfiguradaClient();
		}
		log.info("Servicio de IA configurado en {}", propiedades.url());
		if (!propiedades.conToken()) {
			log.warn("Sin SAD_UCB_IA_TOKEN: si el servicio de IA tiene token, responderá 401 a todo. Sin token en los "
					+ "dos lados solo sirve en local, con la IA escuchando en 127.0.0.1");
		}
		return HttpIaClient.crear(propiedades);
	}
}
