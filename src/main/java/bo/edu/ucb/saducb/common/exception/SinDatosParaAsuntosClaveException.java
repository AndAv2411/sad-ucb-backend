package bo.edu.ucb.saducb.common.exception;

/**
 * Se pidieron asuntos clave a la IA sin perfil de la entidad (1.1 y 1.2 vacías) y sin riesgos en 4.3. Sin nada del
 * proyecto, el modelo inventa una entidad: mejor decir qué falta (B7c, 2026-10-08).
 */
public class SinDatosParaAsuntosClaveException extends RuntimeException {

	public SinDatosParaAsuntosClaveException() {
		super("La IA todavía no tiene datos del proyecto para sugerir asuntos clave. Describe primero a la entidad en "
				+ "1.1 o 1.2, o registra riesgos en la matriz de 4.3.");
	}
}
