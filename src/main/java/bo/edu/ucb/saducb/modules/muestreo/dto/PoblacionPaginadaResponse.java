package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

public record PoblacionPaginadaResponse(
		List<PoblacionElementoResponse> elementos,
		int pagina,
		int totalPaginas,
		long totalElementos,
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion) {
}
