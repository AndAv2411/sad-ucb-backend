package bo.edu.ucb.saducb.common.exception;

/**
 * Aprobar o rechazar el flujograma de un ciclo (V63, P8) mirando otros archivos que los vigentes: alguien subió, guardó
 * desde el editor o borró uno mientras tanto. No se guarda nada; el cliente vuelve a cargar los archivos.
 */
public class FlujogramaDesactualizadoException extends RuntimeException {

	public FlujogramaDesactualizadoException() {
		super("Los flujogramas de este ciclo cambiaron mientras los revisabas: vuelve a cargarlos y revísalos de nuevo.");
	}
}
