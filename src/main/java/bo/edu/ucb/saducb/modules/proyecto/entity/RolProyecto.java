package bo.edu.ucb.saducb.modules.proyecto.entity;

/**
 * Los roles dentro de un proyecto. Desde V37 (pedido de auditoría, 2026-09-30) hay tres firmas por sub-fase:
 * cualquiera elabora, el GERENTE, el SUPERVISOR o el SOCIO revisan, y el SOCIO aprueba. Que el socio también revise
 * (pedido del autor, el mismo día) es lo de una firma de auditoría: responde por todo el encargo y puede hacer lo que
 * hacen los que están debajo. Si revisa y aprueba la misma sub-fase, las dos firmas quedan a su nombre, a la vista.
 */
public enum RolProyecto {
	SOCIO,
	GERENTE,
	SUPERVISOR,
	SENIOR,
	JUNIOR;

	/**
	 * Gerente o supervisor: los revisores <b>de oficio</b>, a los que les llega "espera tu revisión". No es la única
	 * forma de revisar: el socio también puede ({@link #puedeRevisar()}).
	 */
	public boolean esRevisor() {
		return this == GERENTE || this == SUPERVISOR;
	}

	/** Aprueba lo revisado. */
	public boolean esSocio() {
		return this == SOCIO;
	}

	/** Revisar y deshacer la revisión: los revisores y el socio. */
	public boolean puedeRevisar() {
		return esRevisor() || esSocio();
	}

	public boolean esOperativo() {
		return this == SENIOR || this == JUNIOR;
	}

	/**
	 * Quienes conducen el encargo: los revisores y el socio. Observan, recuerdan pendientes, evalúan al equipo,
	 * cambian roles y pueden borrar el proyecto.
	 */
	public boolean esDireccion() {
		return esRevisor() || esSocio();
	}

	/** Como se lee en pantalla («Senior»), para los textos que ve el usuario; el nombre interno queda para la API. */
	public String etiqueta() {
		return name().charAt(0) + name().substring(1).toLowerCase(java.util.Locale.ROOT);
	}
}
