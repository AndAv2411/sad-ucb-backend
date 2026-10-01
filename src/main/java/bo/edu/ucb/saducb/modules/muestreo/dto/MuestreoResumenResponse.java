package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Un muestreo en la lista de la sub-fase 4.2 (V39: puede haber varios, uno por población). */
public record MuestreoResumenResponse(
		Long id,
		String nombre,
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		Integer tamanoMuestra,
		/** No nulo si hay un sorteo vigente. */
		OffsetDateTime ejecutadoEn) {
}
