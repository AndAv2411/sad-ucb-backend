package bo.edu.ucb.saducb.modules.riesgo.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record MaterialidadResponse(
		boolean empresaPie,
		String puntoReferencia,
		BigDecimal valorBase,
		BigDecimal rangoPieMin,
		BigDecimal rangoPieMax,
		BigDecimal porcentajeSeleccionado,
		BigDecimal materialidadCriterioMin,
		BigDecimal materialidadCriterioMax,
		BigDecimal valorCalculado,
		BigDecimal valorRedondeado,
		BigDecimal rangoDesempenoMin,
		BigDecimal rangoDesempenoMax,
		BigDecimal porcentajeDesempeno,
		BigDecimal valorDesempenoCalculado,
		BigDecimal valorDesempenoRedondeado,
		/** Para el bloqueo optimista: se devuelve tal cual en el próximo PUT. {@code null} sin fila todavía. */
		OffsetDateTime version) {

	public static MaterialidadResponse vacio() {
		return new MaterialidadResponse(false, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}
}
