package bo.edu.ucb.saducb.modules.flujograma.dto;

import bo.edu.ucb.saducb.modules.flujograma.entity.EstadoFlujograma;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * El flujograma de un ciclo de la 3.2 (V63, P8): sus archivos vigentes y en qué está. La revisión ({@code motivo},
 * {@code revisadoPor}…) solo viene si sigue valiendo; pendiente, en {@code null}.
 */
public record FlujogramaCicloResponse(
		Long cicloId,
		String cicloNombre,
		List<Long> evidenciaIds,
		EstadoFlujograma estado,
		String motivo,
		Long revisadoPor,
		String revisadoPorNombre,
		OffsetDateTime revisadoEn) {}
