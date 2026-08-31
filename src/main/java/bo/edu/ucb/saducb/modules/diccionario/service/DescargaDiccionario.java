package bo.edu.ucb.saducb.modules.diccionario.service;

import java.util.Optional;

/** Si urlFirmada está presente, el controller redirige; si no, transmite contenido directamente. */
public record DescargaDiccionario(
		Optional<String> urlFirmada, byte[] contenido, String tipoMime, String nombreArchivo) {
}
