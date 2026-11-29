package bo.edu.ucb.saducb.common.exception;

/**
 * Algo que en un proyecto con dirección le corresponde a la dirección (gerente, supervisor o socio): dar un rol de
 * dirección o quitar a otro miembro (revisión del 2026-11-29). 403, con un título propio para que la pantalla lo diga.
 */
public class SoloDireccionException extends RuntimeException {

	private final String titulo;

	public SoloDireccionException(String titulo, String mensaje) {
		super(mensaje);
		this.titulo = titulo;
	}

	public String getTitulo() {
		return titulo;
	}
}
