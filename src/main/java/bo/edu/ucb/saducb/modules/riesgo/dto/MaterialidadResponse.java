package bo.edu.ucb.saducb.modules.riesgo.dto;

import java.math.BigDecimal;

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
		BigDecimal porcentajeDesempeno,
		BigDecimal valorDesempenoCalculado,
		BigDecimal valorDesempenoRedondeado) {

	public static MaterialidadResponse vacio() {
		return new MaterialidadResponse(false, null, null, null, null, null, null, null, null, null, null, null, null);
	}
}
