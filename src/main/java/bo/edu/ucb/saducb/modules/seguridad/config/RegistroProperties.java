package bo.edu.ucb.saducb.modules.seguridad.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * sad-ucb.registro.* — ver application.yaml. Con qué correos se puede crear una cuenta por cuenta propia (registro con
 * contraseña o con Google). Pedido del autor del 2026-10-16: solo correos institucionales. Las cuentas que crea el
 * administrador no pasan por acá.
 */
@ConfigurationProperties("sad-ucb.registro")
public record RegistroProperties(@DefaultValue("ucb.edu.bo") List<String> dominiosPermitidos) {

	/** Vacía = cualquier correo. El dominio tiene que ser exactamente uno de la lista (un subdominio no vale). */
	public boolean admite(String email) {
		return ListaDeDominios.admite(dominiosPermitidos, email);
	}

	/** Los dominios como se le muestran al usuario: «@ucb.edu.bo» o «@ucb.edu.bo o @otra.edu.bo». */
	public String paraMostrar() {
		return String.join(" o ", ListaDeDominios.normalizados(dominiosPermitidos).stream().map(d -> "@" + d).toList());
	}
}
