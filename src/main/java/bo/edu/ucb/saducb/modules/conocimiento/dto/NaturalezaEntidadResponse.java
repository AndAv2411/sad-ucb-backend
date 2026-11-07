package bo.edu.ucb.saducb.modules.conocimiento.dto;

import java.time.OffsetDateTime;

/** Con el entorno de TI y las partes relacionadas (V69). */
public record NaturalezaEntidadResponse(
		String actividadPrincipal,
		String estructuraPropiedad,
		String principalesClientes,
		String entornoTi,
		String partesRelacionadas,
		OffsetDateTime version) {

	public static NaturalezaEntidadResponse vacio() {
		return new NaturalezaEntidadResponse(null, null, null, null, null, null);
	}
}
