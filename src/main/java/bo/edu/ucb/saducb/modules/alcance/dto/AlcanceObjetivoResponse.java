package bo.edu.ucb.saducb.modules.alcance.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AlcanceObjetivoResponse(
		String objetivoPrincipal,
		String objetivosEspecificos,
		String alcanceTrabajo,
		String enfoqueAuditoria,
		List<MiembroEquipoDto> equipo,
		OffsetDateTime version) {

	public static AlcanceObjetivoResponse vacio() {
		return new AlcanceObjetivoResponse(null, null, null, null, List.of(), null);
	}
}
