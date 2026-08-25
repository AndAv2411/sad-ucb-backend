package bo.edu.ucb.saducb.modules.alcance.dto;

import java.util.List;

public record AlcanceObjetivoResponse(
		String objetivoPrincipal, String objetivosEspecificos, String alcanceTrabajo, List<MiembroEquipoDto> equipo) {

	public static AlcanceObjetivoResponse vacio() {
		return new AlcanceObjetivoResponse(null, null, null, List.of());
	}
}
