package bo.edu.ucb.saducb.shared.ia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bo.edu.ucb.saducb.common.exception.IaNoDisponibleException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El token compartido con el servicio de IA (2026-11-30, hallazgo #1 de la revisión de la IA): se manda en cada
 * llamada si está configurado, no se manda si no, no aparece al imprimir la configuración, y un 401 es «IA no
 * disponible», no un 500. Contra un servidor HTTP de verdad, sin Spring.
 */
class HttpIaClientTokenTest {

	private static final String TOKEN = "token-de-prueba-123";
	private static final String BASE = "{\"documentos\": 2, \"fragmentos\": 10, \"desactualizados\": 0, "
			+ "\"modelo_embeddings\": \"m\"}";

	private HttpServer servidor;
	private final List<String> recibidas = new CopyOnWriteArrayList<>();
	private volatile int estado = 200;

	@BeforeEach
	void levantar() throws Exception {
		servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		servidor.createContext("/", intercambio -> {
			recibidas.add(String.valueOf(intercambio.getRequestHeaders().getFirst("Authorization")));
			byte[] cuerpo = (estado == 200 ? BASE : "{\"detail\": \"Falta el token del servicio.\"}")
					.getBytes(StandardCharsets.UTF_8);
			intercambio.getResponseHeaders().add("Content-Type", "application/json");
			intercambio.sendResponseHeaders(estado, cuerpo.length);
			intercambio.getResponseBody().write(cuerpo);
			intercambio.close();
		});
		servidor.start();
	}

	@AfterEach
	void bajar() {
		servidor.stop(0);
	}

	private HttpIaClient cliente(String token) {
		String url = "http://127.0.0.1:" + servidor.getAddress().getPort();
		return HttpIaClient.crear(new IaProperties(url, Duration.ofSeconds(2), Duration.ofSeconds(5), token));
	}

	@Test
	void conTokenLoMandaComoBearer() {
		assertThat(cliente(TOKEN).estadoBase().documentos()).isEqualTo(2);
		assertThat(recibidas).containsExactly("Bearer " + TOKEN);
	}

	@Test
	void conTokenLoMandaTambienEnLasSugerencias() {
		estado = 401; // basta con ver la cabecera: la respuesta no importa
		assertThatThrownBy(() -> cliente(TOKEN).sugerirRiesgos(new SolicitudSugerenciasRiesgo(
				1L, java.util.Map.of(), List.of(), List.of(), 5, 6, null, List.of(), List.of())))
				.isInstanceOf(IaNoDisponibleException.class);
		assertThat(recibidas).containsExactly("Bearer " + TOKEN);
	}

	@Test
	void sinTokenNoMandaLaCabecera() {
		cliente("").estadoBase();
		cliente(null).estadoBase();
		assertThat(recibidas).containsExactly("null", "null");
	}

	@Test
	void unTokenRechazadoEsIaNoDisponible() {
		estado = 401;
		assertThatThrownBy(() -> cliente("otro").estadoBase()).isInstanceOf(IaNoDisponibleException.class);
	}

	@Test
	void laConfiguracionImpresaNoMuestraElToken() {
		IaProperties propiedades = new IaProperties("http://ia", Duration.ofSeconds(5), Duration.ofMinutes(5), TOKEN);
		assertThat(propiedades.toString()).doesNotContain(TOKEN).contains("token=(configurado)");
		assertThat(new IaProperties("http://ia", null, null, " ").conToken()).isFalse();
	}
}
