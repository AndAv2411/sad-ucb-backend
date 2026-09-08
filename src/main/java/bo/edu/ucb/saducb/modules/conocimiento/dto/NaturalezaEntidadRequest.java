package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;

public record NaturalezaEntidadRequest(
		String actividadPrincipal, String estructuraPropiedad, String principalesClientes, OffsetDateTime version) {
}
