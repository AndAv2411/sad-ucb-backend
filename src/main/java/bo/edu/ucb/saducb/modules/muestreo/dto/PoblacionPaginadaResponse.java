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
		BigDecimal totalMontoPoblacion,
		// V42: los nombres de las columnas del Excel (null si se importó antes) y los de las que usa el sistema.
		List<String> columnas,
		EtiquetasPoblacion etiquetas) {
}
