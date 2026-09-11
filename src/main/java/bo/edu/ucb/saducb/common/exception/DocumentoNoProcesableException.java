package bo.edu.ucb.saducb.common.exception;

/** El servicio de IA rechazó un documento; por ejemplo, un PDF escaneado del que no se puede extraer texto. */
public class DocumentoNoProcesableException extends RuntimeException {

	/** @param motivo el que dio el servicio de IA, o null si no dio ninguno */
	public DocumentoNoProcesableException(String motivo) {
		super(motivo == null
				? "El servicio de IA no pudo procesar el documento."
				: "El servicio de IA no pudo procesar el documento: " + motivo);
	}
}
