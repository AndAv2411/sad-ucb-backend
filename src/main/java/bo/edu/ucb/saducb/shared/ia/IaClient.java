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
	 */
	int indexarDocumento(long documentoId, String nombreArchivo, byte[] contenido, String tipoMime);

	/** Borra todos los fragmentos del documento. Sobre uno que no tiene fragmentos no hace nada. */
	void retirarDocumento(long documentoId);
}
