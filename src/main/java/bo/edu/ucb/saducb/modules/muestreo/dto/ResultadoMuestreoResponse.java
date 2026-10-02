package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * El sorteo vigente con los parámetros que lo reproducen: con la misma población, las mismas partidas específicas, el
 * mismo tamaño, el mismo rango y la misma semilla, sale exactamente esta selección. Es lo que va al papel de trabajo.
 *
 * @param elementos las partidas específicas primero y después los sorteados, cada grupo por número de registro
 */
public record ResultadoMuestreoResponse(
		OffsetDateTime ejecutadoEn,
		Long semilla,
		Integer tamanoMuestra,
		int registroDesde,
		int registroHasta,
		boolean permitirDuplicados,
		int partidasEspecificas,
		int sorteados,
		List<MuestreoElementoResponse> elementos,
		// V42: los nombres de las columnas del Excel (null si se importó antes) y los de las que usa el sistema.
		List<String> columnas,
		EtiquetasPoblacion etiquetas) {
}
