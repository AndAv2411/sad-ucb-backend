package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.TipoSorteo;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Un sorteo del historial (V75): quién y cuándo, si dio la muestra o fue de prueba, los parámetros con que se hizo y
 * la justificación del tamaño que había entonces. `vigente`: es el sorteo que dio la muestra que está en pie.
 */
public record SorteoHistorialResponse(
		Long id,
		TipoSorteo tipo,
		boolean vigente,
		OffsetDateTime ejecutadoEn,
		String usuarioNombre,
		Long semilla,
		Integer tamanoMuestra,
		Integer registroDesde,
		Integer registroHasta,
		boolean permitirDuplicados,
		Integer partidasEspecificas,
		Integer registrosPoblacion,
		List<Integer> posiciones,
		String justificacion) {
}
