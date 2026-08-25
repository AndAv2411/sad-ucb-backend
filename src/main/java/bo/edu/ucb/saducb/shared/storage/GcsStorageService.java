package bo.edu.ucb.saducb.shared.storage;

import bo.edu.ucb.saducb.common.exception.ArchivoNoEncontradoException;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import java.net.URL;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Sin activar todavía — no hay proyecto de GCP ni credenciales (ver NEXT_STEPS.md). Queda lista
 * para cuando existan: basta con sad-ucb.storage.tipo=gcs y credenciales vía
 * GOOGLE_APPLICATION_CREDENTIALS.
 */
@Service
@ConditionalOnProperty(name = "sad-ucb.storage.tipo", havingValue = "gcs")
public class GcsStorageService implements StorageService {

	private static final long EXPIRACION_URL_MINUTOS = 15;

	private final Storage storage;
	private final String bucket;

	public GcsStorageService(@Value("${sad-ucb.storage.gcs.bucket}") String bucket) {
		this.storage = StorageOptions.getDefaultInstance().getService();
		this.bucket = bucket;
	}

	@Override
	public String subir(String rutaObjeto, byte[] contenido, String tipoMime) {
		BlobId blobId = BlobId.of(bucket, rutaObjeto);
		BlobInfo blobInfo = BlobInfo.newBuilder(blobId).setContentType(tipoMime).build();
		storage.create(blobInfo, contenido);
		return rutaObjeto;
	}

	@Override
	public Optional<String> generarUrlFirmada(String urlStorage) {
		BlobInfo blobInfo = BlobInfo.newBuilder(BlobId.of(bucket, urlStorage)).build();
		URL url = storage.signUrl(
				blobInfo,
				EXPIRACION_URL_MINUTOS,
				TimeUnit.MINUTES,
				Storage.SignUrlOption.withV4Signature());
		return Optional.of(url.toString());
	}

	@Override
	public byte[] leer(String urlStorage) {
		Blob blob = storage.get(BlobId.of(bucket, urlStorage));
		if (blob == null) {
			throw new ArchivoNoEncontradoException(urlStorage);
		}
		return blob.getContent();
	}

	@Override
	public void borrar(String urlStorage) {
		storage.delete(BlobId.of(bucket, urlStorage));
	}
}
