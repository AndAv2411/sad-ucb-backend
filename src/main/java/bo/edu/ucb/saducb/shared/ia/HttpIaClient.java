package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.BaseConocimientoVaciaException;
import bo.edu.ucb.saducb.common.exception.DocumentoNoProcesableException;
import bo.edu.ucb.saducb.common.exception.IaNoDisponibleException;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente HTTP del servicio de IA. Contrato (HANDOFF.md §7):
 *
 * <pre>
 * POST   /ia/documentos/{documentoId}   multipart, "archivo" y "titulo" → 200 {"fragmentos": n}
 * DELETE /ia/documentos/{documentoId}                                   → 200 {"eliminados": n}
 * POST   /ia/extraer-texto              multipart, parte "archivo"      → 200 {"texto": "..."}
 * POST   /ia/sugerir-riesgos            JSON (snake_case)               → 200 {"sugerencias": [...], "respaldo", ...}
 * POST   /ia/sugerir-procedimientos     JSON (snake_case)               → 200 {"sugerencias": [...], "respaldo", ...}
 * POST   /ia/sugerir-asuntos-clave      JSON (snake_case)               → 200 {"sugerencias": [...], "respaldo", ...}
 * POST   /ia/sugerir-preguntas-control  JSON (snake_case)               → 200 {"sugerencias": [...], "respaldo", ...}
 * GET    /ia/base                                                       → 200 {"documentos", "fragmentos", ...}
 * </pre>
 *
 * Desde el 2026-10-08 las sugerencias responden también sin base de conocimientos ({@code respaldo}), y no hay 409
 * «sin normas»; si llegara de un servicio viejo, se lee como base vacía.
 *
 * Un 400/413/415/422 describe un problema del documento, y su "detail" se le muestra al usuario. Cualquier
 * otro fallo —sin conexión, timeout, 5xx, otro 4xx o una respuesta inesperada— es "IA no disponible".
 */
class HttpIaClient implements IaClient {

	private static final Logger log = LoggerFactory.getLogger(HttpIaClient.class);

	private static final Set<Integer> RECHAZOS_DEL_DOCUMENTO = Set.of(400, 413, 415, 422);

	/** Solo para guardar la respuesta cruda del modelo en rag_consulta_log. */
	private static final JsonMapper JSON = JsonMapper.builder().build();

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
		RestClient.Builder constructor = RestClient.builder().baseUrl(propiedades.url()).requestFactory(fabrica);
		if (propiedades.conToken()) {
			// En cada llamada (2026-11-30): la IA responde 401 a cualquier otra cosa que no sea /health.
			constructor.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + propiedades.token().strip());
		}
		return new HttpIaClient(constructor.build());
	}

	@Override
	public int indexarDocumento(long documentoId, String nombreArchivo, String titulo, byte[] contenido, String tipoMime) {
		MultiValueMap<String, Object> partes = multipart(nombreArchivo, contenido, tipoMime);
		if (titulo != null && !titulo.isBlank()) {
			partes.add("titulo", titulo);
		}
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
			throw new IaNoDisponibleException("Respuesta inesperada al indexar el documento " + documentoId);
		}
		return fragmentos.intValue();
	}

	@Override
	public String extraerTexto(String nombreArchivo, byte[] contenido, String tipoMime) {
		Map<?, ?> respuesta;
		try {
			respuesta = restClient.post()
					.uri("/ia/extraer-texto")
					.contentType(MediaType.MULTIPART_FORM_DATA)
					.body(multipart(nombreArchivo, contenido, tipoMime))
					.retrieve()
					.body(Map.class);
		} catch (RestClientException ex) {
			throw traducir(ex, "extraer el texto de un archivo");
		}
		if (respuesta == null || !(respuesta.get("texto") instanceof String texto)) {
			log.error("Respuesta inesperada del servicio de IA al extraer texto: {}", respuesta);
			throw new IaNoDisponibleException("Respuesta inesperada al extraer el texto de un documento");
		}
		return texto;
	}

	@Override
	public RespuestaSugerenciasRiesgo sugerirRiesgos(SolicitudSugerenciasRiesgo solicitud) {
		Map<String, Object> cuerpo = new LinkedHashMap<>();
		cuerpo.put("proyecto_id", solicitud.proyectoId());
		cuerpo.put("perfil_entidad", solicitud.perfilEntidad());
		cuerpo.put("cuestionarios", solicitud.cuestionarios().stream()
				.map(c -> Map.of("nombre", c.nombre(), "texto", c.texto()))
				.toList());
		cuerpo.put("riesgos_existentes", solicitud.riesgosExistentes());
		cuerpo.put("maximo", solicitud.maximo());
		cuerpo.put("top_k", solicitud.topK());
		cuerpo.put("contexto", solicitud.contexto());
		cuerpo.put("excluir_documentos", solicitud.excluirDocumentos());
		cuerpo.put("ciclos", solicitud.ciclos());

		Map<?, ?> respuesta = consultar("/ia/sugerir-riesgos", cuerpo);
		try {
			return leerSugerencias(respuesta);
		} catch (RuntimeException ex) {
			log.error("Respuesta inesperada del servicio de IA al sugerir riesgos: {}", respuesta, ex);
			throw new IaNoDisponibleException("Respuesta inesperada al sugerir riesgos: " + ex);
		}
	}

	@Override
	public RespuestaSugerenciasProcedimiento sugerirProcedimientos(SolicitudSugerenciasProcedimiento solicitud) {
		Map<String, Object> cuerpo = new LinkedHashMap<>();
		cuerpo.put("proyecto_id", solicitud.proyectoId());
		cuerpo.put("riesgos", solicitud.riesgos().stream()
				.map(r -> {
					Map<String, Object> m = new LinkedHashMap<>();
					m.put("id", r.id());
					m.put("descripcion", r.descripcion());
					m.put("categoria", r.categoria());
					m.put("nivel", r.nivel());
					m.put("deteccion", r.deteccion());
					m.put("estrategia", r.estrategia());
					m.put("comentarios", r.comentarios());
					return m;
				})
				.toList());
		cuerpo.put("procedimientos_existentes", solicitud.procedimientosExistentes());
		cuerpo.put("maximo", solicitud.maximo());
		cuerpo.put("por_riesgo", solicitud.porRiesgo());
		cuerpo.put("top_k", solicitud.topK());
		cuerpo.put("contexto", solicitud.contexto());
		cuerpo.put("excluir_documentos", solicitud.excluirDocumentos());

		Map<?, ?> respuesta = consultar("/ia/sugerir-procedimientos", cuerpo);
		try {
			List<RespuestaSugerenciasProcedimiento.Sugerencia> sugerencias = new ArrayList<>();
			for (Object o : (List<?>) respuesta.get("sugerencias")) {
				Map<?, ?> s = (Map<?, ?>) o;
				sugerencias.add(new RespuestaSugerenciasProcedimiento.Sugerencia(
						((Number) s.get("riesgo_id")).longValue(),
						(String) s.get("procedimiento"),
						(String) s.get("asercion"),
						(String) s.get("cuenta"),
						(String) s.get("referencia_nia"),
						(String) s.get("justificacion")));
			}
			List<String> normas = normasDe(respuesta);
			return new RespuestaSugerenciasProcedimiento(
					sugerencias,
					normas,
					RespaldoNormativo.de(respuesta.get("respaldo"), !normas.isEmpty()),
					(String) respuesta.get("modelo"),
					(String) respuesta.get("prompt_usado"),
					JSON.writeValueAsString(respuesta.get("respuesta_modelo")));
		} catch (RuntimeException ex) {
			log.error("Respuesta inesperada del servicio de IA al sugerir procedimientos: {}", respuesta, ex);
			throw new IaNoDisponibleException("Respuesta inesperada al sugerir procedimientos: " + ex);
		}
	}

	@Override
	public RespuestaSugerenciasAsuntoClave sugerirAsuntosClave(SolicitudSugerenciasAsuntoClave solicitud) {
		Map<String, Object> cuerpo = new LinkedHashMap<>();
		cuerpo.put("proyecto_id", solicitud.proyectoId());
		cuerpo.put("perfil_entidad", solicitud.perfilEntidad());
		cuerpo.put("riesgos", solicitud.riesgos().stream()
				.map(r -> {
					// LinkedHashMap y no Map.of: la categoría y el nivel pueden ser null.
					Map<String, Object> m = new LinkedHashMap<>();
					m.put("descripcion", r.descripcion());
					m.put("categoria", r.categoria());
					m.put("nivel", r.nivel());
					return m;
				})
				.toList());
		cuerpo.put("asuntos_existentes", solicitud.asuntosExistentes());
		cuerpo.put("maximo", solicitud.maximo());
		cuerpo.put("top_k", solicitud.topK());
		cuerpo.put("contexto", solicitud.contexto());
		cuerpo.put("excluir_documentos", solicitud.excluirDocumentos());

		Map<?, ?> respuesta = consultar("/ia/sugerir-asuntos-clave", cuerpo);
		try {
			List<RespuestaSugerenciasAsuntoClave.Sugerencia> sugerencias = new ArrayList<>();
			for (Object o : (List<?>) respuesta.get("sugerencias")) {
				Map<?, ?> s = (Map<?, ?>) o;
				sugerencias.add(new RespuestaSugerenciasAsuntoClave.Sugerencia(
						(String) s.get("titulo"),
						(String) s.get("practica_empresa"),
						(String) s.get("criterio_normativo"),
						(String) s.get("respuesta_auditor"),
						(String) s.get("fuente"),
						(String) s.get("justificacion")));
			}
			List<String> normas = normasDe(respuesta);
			return new RespuestaSugerenciasAsuntoClave(
					sugerencias,
					normas,
					RespaldoNormativo.de(respuesta.get("respaldo"), !normas.isEmpty()),
					(String) respuesta.get("modelo"),
					(String) respuesta.get("prompt_usado"),
					JSON.writeValueAsString(respuesta.get("respuesta_modelo")));
		} catch (RuntimeException ex) {
			log.error("Respuesta inesperada del servicio de IA al sugerir asuntos clave: {}", respuesta, ex);
			throw new IaNoDisponibleException("Respuesta inesperada al sugerir asuntos clave: " + ex);
		}
	}

	@Override
	public RespuestaSugerenciasPreguntaControl sugerirPreguntasControl(SolicitudSugerenciasPreguntaControl solicitud) {
		Map<String, Object> cuerpo = new LinkedHashMap<>();
		cuerpo.put("proyecto_id", solicitud.proyectoId());
		cuerpo.put("perfil_entidad", solicitud.perfilEntidad());
		cuerpo.put("ciclo", solicitud.ciclo());
		cuerpo.put("entendimiento", solicitud.entendimiento());
		cuerpo.put("preguntas_existentes", solicitud.preguntasExistentes());
		cuerpo.put("maximo", solicitud.maximo());
		cuerpo.put("top_k", solicitud.topK());
		cuerpo.put("contexto", solicitud.contexto());
		cuerpo.put("excluir_documentos", solicitud.excluirDocumentos());

		Map<?, ?> respuesta = consultar("/ia/sugerir-preguntas-control", cuerpo);
		try {
			List<RespuestaSugerenciasPreguntaControl.Sugerencia> sugerencias = new ArrayList<>();
			for (Object o : (List<?>) respuesta.get("sugerencias")) {
				Map<?, ?> s = (Map<?, ?>) o;
				sugerencias.add(new RespuestaSugerenciasPreguntaControl.Sugerencia(
						(String) s.get("pregunta"), (String) s.get("fuente"), (String) s.get("justificacion")));
			}
			List<String> normas = normasDe(respuesta);
			return new RespuestaSugerenciasPreguntaControl(
					sugerencias,
					normas,
					RespaldoNormativo.de(respuesta.get("respaldo"), !normas.isEmpty()),
					(String) respuesta.get("modelo"),
					(String) respuesta.get("prompt_usado"),
					JSON.writeValueAsString(respuesta.get("respuesta_modelo")));
		} catch (RuntimeException ex) {
			log.error("Respuesta inesperada del servicio de IA al sugerir preguntas de control: {}", respuesta, ex);
			throw new IaNoDisponibleException("Respuesta inesperada al sugerir preguntas de control: " + ex);
		}
	}

	/**
	 * Un POST JSON a uno de los puntos del candado. Un 409 solo llega de un servicio anterior al 2026-10-08 (base de
	 * conocimientos vacía; hoy responde igual, con {@code respaldo}); un 400/422 acá no es un
	 * documento del usuario sino una solicitud mal armada por este backend, así que no se le muestra el detalle y se
	 * trata como una falla del servicio.
	 */
	private Map<?, ?> consultar(String ruta, Map<String, Object> cuerpo) {
		try {
			Map<?, ?> respuesta = restClient.post()
					.uri(ruta)
					.contentType(MediaType.APPLICATION_JSON)
					.body(cuerpo)
					.retrieve()
					.body(Map.class);
			if (respuesta == null) {
				throw new IaNoDisponibleException("Respuesta vacía de " + ruta);
			}
			return respuesta;
		} catch (HttpClientErrorException ex) {
			if (ex.getStatusCode().value() == 409) {
				throw new BaseConocimientoVaciaException();
			}
			if (esTokenRechazado(ex)) {
				log.error("El servicio de IA rechazó el token en {}: revisar que SAD_UCB_IA_TOKEN sea el mismo en el "
						+ "backend y en la IA", ruta);
			} else {
				log.warn("El servicio de IA rechazó la solicitud a {}: {}", ruta, ex.getMessage());
			}
			throw new IaNoDisponibleException("Rechazó la solicitud a " + ruta + ": " + ex.getMessage());
		} catch (RestClientException ex) {
			throw traducir(ex, "consultar " + ruta);
		}
	}

	private static List<String> normasDe(Map<?, ?> r) {
		return r.get("fragmentos") instanceof List<?> fragmentos
				? fragmentos.stream().map(f -> String.valueOf(((Map<?, ?>) f).get("referencia"))).toList()
				: List.of();
	}

	private static RespuestaSugerenciasRiesgo leerSugerencias(Map<?, ?> r) {
		List<RespuestaSugerenciasRiesgo.Sugerencia> sugerencias = new ArrayList<>();
		for (Object o : (List<?>) r.get("sugerencias")) {
			Map<?, ?> s = (Map<?, ?>) o;
			sugerencias.add(new RespuestaSugerenciasRiesgo.Sugerencia(
					(String) s.get("descripcion"),
					(String) s.get("categoria"),
					corto(s.get("impacto")),
					corto(s.get("probabilidad")),
					(String) s.get("referencia_nia"),
					(String) s.get("justificacion"),
					// Un servicio de IA anterior al 2026-10-01 no lo manda: queda null, no rompe.
					(String) s.get("justificacion_nivel")));
		}
		List<String> normas = normasDe(r);
		return new RespuestaSugerenciasRiesgo(
				sugerencias,
				normas,
				Boolean.TRUE.equals(r.get("contexto_recortado")),
				RespaldoNormativo.de(r.get("respaldo"), !normas.isEmpty()),
				(String) r.get("modelo"),
				(String) r.get("prompt_usado"),
				JSON.writeValueAsString(r.get("respuesta_modelo")));
	}

	private static Short corto(Object valor) {
		return valor instanceof Number n ? n.shortValue() : null;
	}

	/**
	 * Multipart armado a mano y no con MultipartBodyBuilder: esa clase carga tipos de reactive-streams, que este
	 * backend (servlet, no reactivo) no tiene en el classpath.
	 */
	private static MultiValueMap<String, Object> multipart(String nombreArchivo, byte[] contenido, String tipoMime) {
		ByteArrayResource archivo = new ByteArrayResource(contenido) {
			@Override
			public String getFilename() {
				return nombreArchivo;
			}
		};
		HttpHeaders cabecerasArchivo = new HttpHeaders();
		cabecerasArchivo.setContentType(MediaType.parseMediaType(
				tipoMime == null || tipoMime.isBlank() ? MediaType.APPLICATION_OCTET_STREAM_VALUE : tipoMime));
		MultiValueMap<String, Object> partes = new LinkedMultiValueMap<>();
		partes.add("archivo", new HttpEntity<>(archivo, cabecerasArchivo));
		return partes;
	}

	@Override
	public EstadoBaseIa estadoBase() {
		try {
			Map<?, ?> r = restClient.get().uri("/ia/base").retrieve().body(Map.class);
			if (r == null) {
				throw new IaNoDisponibleException("Respuesta vacía de /ia/base");
			}
			return new EstadoBaseIa(
					((Number) r.get("documentos")).intValue(),
					((Number) r.get("fragmentos")).intValue(),
					((Number) r.get("desactualizados")).intValue(),
					(String) r.get("modelo_embeddings"));
		} catch (RestClientException | ClassCastException | NullPointerException ex) {
			log.warn("El servicio de IA no informó el estado de su base: {}", ex.getMessage());
			throw new IaNoDisponibleException("No informó el estado de su base: " + ex);
		}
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
		if (esTokenRechazado(ex)) {
			log.error("El servicio de IA rechazó el token al {}: revisar que SAD_UCB_IA_TOKEN sea el mismo en el "
					+ "backend y en la IA", operacion);
		} else {
			log.warn("El servicio de IA falló al {}: {}", operacion, ex.getMessage());
		}
		return new IaNoDisponibleException("Falló al " + operacion + ": " + ex);
	}

	/** Un 401 de la IA es configuración, no una caída: el token no coincide o falta (2026-11-30). */
	private static boolean esTokenRechazado(RestClientException ex) {
		return ex instanceof HttpClientErrorException rechazo && rechazo.getStatusCode().value() == 401;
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
