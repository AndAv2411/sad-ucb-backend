package bo.edu.ucb.saducb.shared.ia;

/**
 * Cliente del servicio de IA (Python/FastAPI, repositorio aparte). Dos implementaciones, que IaClientConfig
 * elige según sad-ucb.ia.url: la HTTP real y una que responde "no disponible" mientras la URL esté vacía.
 *
 * <p>Un rechazo del documento llega como DocumentoNoProcesableException (400) y cualquier otro fallo del
 * servicio como IaNoDisponibleException (503): la IA es un asistente opcional y el resto del sistema no
 * depende de ella (HANDOFF.md §7).
 */
public interface IaClient {

	/**
	 * Indexa un documento de la base de conocimiento: el servicio extrae el texto, lo fragmenta, calcula los
	 * embeddings y los guarda en nia_fragmento con este documentoId. Si el documento ya tenía fragmentos, los
	 * reemplaza de forma atómica: si falla, quedan los anteriores. Devuelve cuántos fragmentos generó.
	 *
	 * <p>{@code titulo} es el nombre del documento en el diccionario (2026-10-08): es la fuente que cita la IA
	 * cuando el documento no es una norma, el mismo nombre que el estudiante ve en el diccionario.
	 */
	int indexarDocumento(long documentoId, String nombreArchivo, String titulo, byte[] contenido, String tipoMime);

	/** Borra todos los fragmentos del documento. Sobre uno que no tiene fragmentos no hace nada. */
	void retirarDocumento(long documentoId);

	/** Qué hay en la base de conocimientos (2026-10-08), para el administrador del diccionario. */
	EstadoBaseIa estadoBase();

	/**
	 * El texto de un archivo (PDF, Word .docx o Excel .xlsx), sin guardar nada. Lo usan las sugerencias de riesgos
	 * para leer los cuestionarios de 3.1 <b>antes</b> de enmascararlos: el backend no tiene lector de PDF propio, y
	 * duplicar la extracción en dos lenguajes sería mantener dos veces lo mismo. Un archivo que no se puede leer
	 * llega como DocumentoNoProcesableException, con el motivo.
	 */
	String extraerTexto(String nombreArchivo, byte[] contenido, String tipoMime);

	/**
	 * Punto 1 del candado pedagógico. La solicitud va enmascarada y la respuesta vuelve enmascarada. Si la base de
	 * conocimientos está vacía, BaseConocimientoVaciaException.
	 */
	RespuestaSugerenciasRiesgo sugerirRiesgos(SolicitudSugerenciasRiesgo solicitud);

	/** Punto 2 del candado (5.3). Mismo contrato de enmascarado y de errores que {@link #sugerirRiesgos}. */
	RespuestaSugerenciasProcedimiento sugerirProcedimientos(SolicitudSugerenciasProcedimiento solicitud);

	/** Punto 3 del candado (5.1, B7c). Mismo contrato de enmascarado y de errores que {@link #sugerirRiesgos}. */
	RespuestaSugerenciasAsuntoClave sugerirAsuntosClave(SolicitudSugerenciasAsuntoClave solicitud);

	/**
	 * Preguntas para el cuestionario de control interno de la 3.1 (V74). Mismo contrato de enmascarado y de errores que
	 * {@link #sugerirRiesgos}.
	 */
	RespuestaSugerenciasPreguntaControl sugerirPreguntasControl(SolicitudSugerenciasPreguntaControl solicitud);
}
