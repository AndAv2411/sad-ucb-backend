package bo.edu.ucb.saducb.modules.conocimiento.dto;

public record NaturalezaEntidadResponse(String actividadPrincipal, String estructuraPropiedad, String principalesClientes) {

	public static NaturalezaEntidadResponse vacio() {
		return new NaturalezaEntidadResponse(null, null, null);
	}
}
