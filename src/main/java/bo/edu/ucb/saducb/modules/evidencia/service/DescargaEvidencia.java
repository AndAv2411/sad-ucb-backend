package bo.edu.ucb.saducb.modules.evidencia.service;

import java.util.Optional;

/** Si urlFirmada está presente, el controller redirige; si no, transmite contenido directamente. */
public record DescargaEvidencia(
		Optional<String> urlFirmada, byte[] contenido, String tipoMime, String nombreArchivo) {
}
