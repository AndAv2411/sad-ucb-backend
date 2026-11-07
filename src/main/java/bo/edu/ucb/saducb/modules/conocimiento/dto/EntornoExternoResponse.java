package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * El marco regulatorio (leyes y entes que rigen a la entidad) y el marco normativo (normas contables
 * y de auditoría del encargo) son dos componentes String contiguos: invertirlos compila sin ninguna
 * advertencia. ConocimientoControllerTest los cubre con textos distintos y reconocibles.
 */
public record EntornoExternoResponse(
		String sectorEconomico,
		String marcoRegulatorio,
		String marcoNormativo,
		String factoresEconomicosActuales,
		String objetivosEstrategias,
		/** V69 (NIA 250). */
		String cumplimientoLeyes,
		List<CompetidorDto> competidores,
		OffsetDateTime version) {

	public static EntornoExternoResponse vacio() {
		return new EntornoExternoResponse(null, null, null, null, null, null, List.of(), null);
	}
}
