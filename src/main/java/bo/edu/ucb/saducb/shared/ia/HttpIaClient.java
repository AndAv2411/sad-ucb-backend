package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.DocumentoNoProcesableException;
import bo.edu.ucb.saducb.common.exception.IaNoDisponibleException;
import java.net.http.HttpClient;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Cliente HTTP del servicio de IA. Contrato (HANDOFF.md §7):
 *
 * <pre>
 * POST   /ia/documentos/{documentoId}   multipart, parte "archivo"   → 200 {"fragmentos": n}
 * DELETE /ia/documentos/{documentoId}                                → 200 {"eliminados": n}
 * </pre>
 *
 * Un 400/413/415/422 describe un problema del documento, y su "detail" se le muestra al usuario. Cualquier
 * otro fallo —sin conexión, timeout, 5xx, otro 4xx o una respuesta inesperada— es "IA no disponible".
 */
class HttpIaClient implements IaClient {

	private static final Logger log = LoggerFactory.getLogger(HttpIaClient.class);

	private static final Set<Integer> RECHAZOS_DEL_DOCUMENTO = Set.of(400, 413, 415, 422);

	private final RestClient restClient;

	HttpIaClient(RestClient restClient) {
		this.restClient = restClient;
	}

	static HttpIaClient crear(IaProperties propiedades) {
		// HTTP/1.1 explícito: por defecto el cliente del JDK intenta pasar a HTTP/2 sin TLS (h2c), que uvicorn
		// no habla.
		HttpClient httpClient = HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.connectTimeout(propiedades.timeoutConexion())
				.build();
		JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(httpClient);
		fabrica.setReadTimeout(propiedades.timeoutRespuesta());
		return new HttpIaClient(RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica).build());
	}

	@Override
	public int indexarDocumento(long documentoId, String nombreArchivo, byte[] contenido, String tipoMime) {
		// Multipart armado a mano y no con MultipartBodyBuilder: esa clase carga tipos de reactive-streams, que
		// este backend (servlet, no reactivo) no tiene en el classpath.
		ByteArrayResource archivo = new ByteArrayResource(contenido) {
			@Override
			public String getFilename() {
				return nombreArchivo;
			}
		};
		HttpHeaders cabecerasArchivo = new HttpHeaders();
		cabecerasArchivo.setContentType(MediaType.parseMediaType(tipoMime));
		MultiValueMap<String, Object> partes = new LinkedMultiValueMap<>();
		partes.add("archivo", new HttpEntity<>(archivo, cabecerasArchivo));

		Map<?, ?> respuesta;
		try {
			respuesta = restClient.post()
					.uri("/ia/documentos/{id}", documentoId)
					.contentType(MediaType.MULTIPART_FORM_DATA)
					.body(partes)
					.retrieve()
					.body(Map.class);
		} catch (RestClientException ex) {
			throw traducir(ex, "indexar el documento " + documentoId);
		}
		if (respuesta == null || !(respuesta.get("fragmentos") instanceof Number fragmentos)) {
			log.error("Respuesta inesperada del servicio de IA al indexar el documento {}: {}", documentoId, respuesta);
			throw new IaNoDisponibleException();
		}
		return fragmentos.intValue();
	}

	@Override
	public void retirarDocumento(long documentoId) {
		try {
			restClient.delete().uri("/ia/documentos/{id}", documentoId).retrieve().toBodilessEntity();
		} catch (RestClientException ex) {
			throw traducir(ex, "retirar el documento " + documentoId);
		}
	}

	private static RuntimeException traducir(RestClientException ex, String operacion) {
		if (ex instanceof HttpClientErrorException rechazo
				&& RECHAZOS_DEL_DOCUMENTO.contains(rechazo.getStatusCode().value())) {
			return new DocumentoNoProcesableException(detalleDe(rechazo));
		}
		log.warn("El servicio de IA falló al {}: {}", operacion, ex.getMessage());
		return new IaNoDisponibleException();
	}

	/** El "detail" con el que responde FastAPI ({"detail": "..."}), o null si el cuerpo no lo trae. */
	private static String detalleDe(RestClientResponseException ex) {
		try {
			Map<?, ?> cuerpo = ex.getResponseBodyAs(Map.class);
			if (cuerpo != null && cuerpo.get("detail") instanceof String detalle && !detalle.isBlank()) {
				return detalle;
			}
		} catch (RuntimeException cuerpoIlegible) {
			// Cuerpo vacío o que no es JSON: queda el mensaje genérico.
		}
		return null;
	}
}
