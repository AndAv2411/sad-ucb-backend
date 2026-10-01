package bo.edu.ucb.saducb.common.exception;

/** Se pidió el resultado de un muestreo que todavía no tiene un sorteo vigente (409). */
public class SinSorteoException extends RuntimeException {

	public SinSorteoException(Long muestreoId) {
		super("El muestreo " + muestreoId + " todavía no tiene un sorteo vigente: hay que sortear antes de descargar el "
				+ "resultado.");
	}
}
