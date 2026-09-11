package bo.edu.ucb.saducb.modules.diccionario;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Servicio de IA falso para los tests: un servidor HTTP del JDK en un puerto libre que registra cada petición y
 * contesta lo que el test le indique.
 */
final class ServicioIaFalso {

	record Peticion(String metodo, String ruta, String tipoContenido, byte[] cuerpo) {}

	private final HttpServer servidor;
	private final List<Peticion> peticiones = new CopyOnWriteArrayList<>();
	private volatile int estado;
	private volatile String cuerpoRespuesta;
	private volatile Duration demora;

	private ServicioIaFalso(HttpServer servidor) {
		this.servidor = servidor;
		reiniciar();
	}

	static ServicioIaFalso iniciar() {
		try {
			HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			ServicioIaFalso falso = new ServicioIaFalso(servidor);
			servidor.createContext("/", falso::atender);
			// Un hilo por petición: una respuesta demorada no frena a las que vienen después.
			servidor.setExecutor(Executors.newCachedThreadPool());
			servidor.start();
			return falso;
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	String url() {
		return "http://127.0.0.1:" + servidor.getAddress().getPort();
	}

	void responder(int estado, String cuerpo) {
		this.estado = estado;
		this.cuerpoRespuesta = cuerpo;
	}

	void demorar(Duration demora) {
		this.demora = demora;
	}

	List<Peticion> peticiones() {
		return List.copyOf(peticiones);
	}

	void reiniciar() {
		peticiones.clear();
		estado = 200;
		cuerpoRespuesta = "{\"fragmentos\": 1}";
		demora = Duration.ZERO;
	}

	void detener() {
		servidor.stop(0);
	}

	private void atender(HttpExchange intercambio) throws IOException {
		int estadoRespuesta = estado;
		byte[] respuesta = cuerpoRespuesta.getBytes(StandardCharsets.UTF_8);
		Duration espera = demora;
		try {
			peticiones.add(new Peticion(
					intercambio.getRequestMethod(),
					intercambio.getRequestURI().getPath(),
					intercambio.getRequestHeaders().getFirst("Content-Type"),
					intercambio.getRequestBody().readAllBytes()));
			Thread.sleep(espera.toMillis());
			intercambio.getResponseHeaders().set("Content-Type", "application/json");
			intercambio.sendResponseHeaders(estadoRespuesta, respuesta.length == 0 ? -1 : respuesta.length);
			if (respuesta.length > 0) {
				intercambio.getResponseBody().write(respuesta);
			}
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		} finally {
			intercambio.close();
		}
	}
}
