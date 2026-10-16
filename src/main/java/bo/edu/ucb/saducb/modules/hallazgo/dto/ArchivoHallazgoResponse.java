package bo.edu.ucb.saducb.modules.hallazgo.dto;

import java.time.OffsetDateTime;

/**
 * Un archivo de un hallazgo (V65, P6), en su versión vigente. {@code propio}: se subió al hallazgo (quitarlo lo borra);
 * si no, es de la sub-fase {@code faseCodigo} y quitarlo solo lo desvincula.
 */
public record ArchivoHallazgoResponse(
		Long evidenciaId,
		String nombreArchivo,
		String tipoMime,
		Long tamanoBytes,
		Long faseId,
		String faseCodigo,
		boolean propio,
		Long subidoPor,
		OffsetDateTime subidoEn) {}
