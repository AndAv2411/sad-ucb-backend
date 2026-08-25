package bo.edu.ucb.saducb.shared.storage;

import java.util.Optional;

public interface StorageService {

	/** Sube el contenido a la ruta dada y devuelve el valor a guardar en evidencia.url_storage. */
	String subir(String rutaObjeto, byte[] contenido, String tipoMime);

	/** URL firmada de descarga, si el backend activo soporta firmarlas (GCS). Vacío si no (local). */
	Optional<String> generarUrlFirmada(String urlStorage);

	/** Lectura directa de los bytes — usado como fallback cuando no hay URL firmada disponible. */
	byte[] leer(String urlStorage);

	void borrar(String urlStorage);
}
