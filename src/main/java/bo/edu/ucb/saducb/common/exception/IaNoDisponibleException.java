package bo.edu.ucb.saducb.common.exception;

/**
 * El servicio de IA no está configurado, no responde, falla o tarda más que el tope. Se responde 503 y el
 * resto del sistema sigue funcionando: la IA es un asistente opcional (degradación elegante, HANDOFF.md §7).
 */
public class IaNoDisponibleException extends RuntimeException {

	/** Qué falló, para «Estado del sistema» (V66); no se muestra al usuario. null si la IA está apagada por configuración. */
	private final String causaTecnica;

	public IaNoDisponibleException() {
		this(null);
	}

	public IaNoDisponibleException(String causaTecnica) {
		super("El servicio de IA no está disponible en este momento. Intenta más tarde; el resto del sistema funciona con normalidad.");
		this.causaTecnica = causaTecnica;
	}

	public String causaTecnica() {
		return causaTecnica;
	}
}
