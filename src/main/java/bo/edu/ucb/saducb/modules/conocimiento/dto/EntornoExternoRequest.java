package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record EntornoExternoRequest(
		String sectorEconomico,
		String marcoRegulatorioEspecifico,
		String factoresEconomicosActuales,
		List<CompetidorDto> competidores,
		OffsetDateTime version) {
}
