package bo.edu.ucb.saducb.shared.ia;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Servicio de IA falso para los tests: un servidor HTTP del JDK en un puerto libre que registra cada petición y
 * contesta lo que el test le indique. Por defecto, lo mismo a cualquier ruta ({@link #responder(int, String)}); con
 * {@link #responder(String, int, String)}, una respuesta propia para una ruta, que es lo que necesitan las
 * sugerencias de riesgos, que llaman a dos endpoints distintos en la misma petición.
 */
public final class ServicioIaFalso {

	public record Peticion(String metodo, String ruta, String tipoContenido, byte[] cuerpo) {

		public String cuerpoComoTexto() {
			return new String(cuerpo, StandardCharsets.UTF_8);
		}
	}

	private record Respuesta(int estado, String cuerpo) {}

	private final HttpServer servidor;
	private final List<Peticion> peticiones = new CopyOnWriteArrayList<>();
	private final Map<String, Respuesta> respuestaPorRuta = new ConcurrentHashMap<>();
	private volatile Respuesta respuestaPorDefecto;
	private volatile Duration demora;

	private ServicioIaFalso(HttpServer servidor) {
		this.servidor = servidor;
		reiniciar();
	}

	public static ServicioIaFalso iniciar() {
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

	public String url() {
		return "http://127.0.0.1:" + servidor.getAddress().getPort();
	}

	/** La respuesta a cualquier ruta que no tenga una propia. */
	public void responder(int estado, String cuerpo) {
		this.respuestaPorDefecto = new Respuesta(estado, cuerpo);
	}

	public void responder(String ruta, int estado, String cuerpo) {
		respuestaPorRuta.put(ruta, new Respuesta(estado, cuerpo));
	}

	public void demorar(Duration demora) {
		this.demora = demora;
	}

	public List<Peticion> peticiones() {
		return List.copyOf(peticiones);
	}

	public List<Peticion> peticiones(String ruta) {
		return peticiones.stream().filter(p -> p.ruta().equals(ruta)).toList();
	}

	public void reiniciar() {
		peticiones.clear();
		respuestaPorRuta.clear();
		respuestaPorDefecto = new Respuesta(200, "{\"fragmentos\": 1}");
		demora = Duration.ZERO;
	}

	public void detener() {
		servidor.stop(0);
	}

	private void atender(HttpExchange intercambio) throws IOException {
		String ruta = intercambio.getRequestURI().getPath();
		Respuesta r = respuestaPorRuta.getOrDefault(ruta, respuestaPorDefecto);
		byte[] respuesta = r.cuerpo().getBytes(StandardCharsets.UTF_8);
		Duration espera = demora;
		try {
			peticiones.add(new Peticion(
					intercambio.getRequestMethod(),
					ruta,
					intercambio.getRequestHeaders().getFirst("Content-Type"),
					intercambio.getRequestBody().readAllBytes()));
			Thread.sleep(espera.toMillis());
			intercambio.getResponseHeaders().set("Content-Type", "application/json");
			intercambio.sendResponseHeaders(r.estado(), respuesta.length == 0 ? -1 : respuesta.length);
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
