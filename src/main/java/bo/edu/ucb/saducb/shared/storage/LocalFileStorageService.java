package bo.edu.ucb.saducb.shared.storage;

import bo.edu.ucb.saducb.common.exception.ArchivoNoEncontradoException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Fallback de desarrollo mientras no haya credenciales de GCS (ver NEXT_STEPS.md). Guarda los
 * archivos en disco local; no hay concepto de URL firmada, así que las descargas se transmiten
 * directamente desde el controller.
 */
@Service
@ConditionalOnProperty(name = "sad-ucb.storage.tipo", havingValue = "local", matchIfMissing = true)
public class LocalFileStorageService implements StorageService {

	private final Path directorioBase;

	public LocalFileStorageService(@Value("${sad-ucb.storage.local.directorio}") String directorio) {
		this.directorioBase = Path.of(directorio).toAbsolutePath().normalize();
	}

	@Override
	public String subir(String rutaObjeto, byte[] contenido, String tipoMime) {
		try {
			Path destino = resolver(rutaObjeto);
			Files.createDirectories(destino.getParent());
			Files.write(destino, contenido);
			return rutaObjeto;
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo guardar el archivo: " + rutaObjeto, ex);
		}
	}

	@Override
	public Optional<String> generarUrlFirmada(String urlStorage) {
		return Optional.empty();
	}

	@Override
	public byte[] leer(String urlStorage) {
		try {
			Path archivo = resolver(urlStorage);
			if (!Files.exists(archivo)) {
				throw new ArchivoNoEncontradoException(urlStorage);
			}
			return Files.readAllBytes(archivo);
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo leer el archivo: " + urlStorage, ex);
		}
	}

	@Override
	public void borrar(String urlStorage) {
		try {
			Files.deleteIfExists(resolver(urlStorage));
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo borrar el archivo: " + urlStorage, ex);
		}
	}

	/** Segunda barrera contra el path traversal (la primera es {@link NombreArchivoSeguro}): nunca fuera de la base. */
	private Path resolver(String rutaObjeto) {
		Path ruta = directorioBase.resolve(rutaObjeto).normalize();
		if (!ruta.startsWith(directorioBase)) {
			throw new IllegalArgumentException("Ruta de almacenamiento fuera del directorio base: " + rutaObjeto);
		}
		return ruta;
	}
}
