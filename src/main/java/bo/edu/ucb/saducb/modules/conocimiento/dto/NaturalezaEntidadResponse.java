package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;

public record NaturalezaEntidadResponse(
		String actividadPrincipal, String estructuraPropiedad, String principalesClientes, OffsetDateTime version) {

	public static NaturalezaEntidadResponse vacio() {
		return new NaturalezaEntidadResponse(null, null, null, null);
	}
}
