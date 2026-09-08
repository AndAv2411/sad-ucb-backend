package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record EntornoExternoResponse(
		String sectorEconomico,
		String marcoRegulatorioEspecifico,
		String factoresEconomicosActuales,
		List<CompetidorDto> competidores,
		OffsetDateTime version) {

	public static EntornoExternoResponse vacio() {
		return new EntornoExternoResponse(null, null, null, List.of(), null);
	}
}
