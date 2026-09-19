package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record EntornoExternoRequest(
		String sectorEconomico,
		String marcoRegulatorio,
		String marcoNormativo,
		String factoresEconomicosActuales,
		String objetivosEstrategias,
		List<CompetidorDto> competidores,
		OffsetDateTime version) {
}
