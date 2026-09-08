package bo.edu.ucb.saducb.modules.alcance.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AlcanceObjetivoRequest(
		String objetivoPrincipal,
		String objetivosEspecificos,
		String alcanceTrabajo,
		List<MiembroEquipoDto> equipo,
		OffsetDateTime version) {
}
