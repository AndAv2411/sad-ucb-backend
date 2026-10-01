package bo.edu.ucb.saducb.modules.riesgo.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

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
		BigDecimal baseMaterialidadEspecifica,
		List<MaterialidadEspecificaDto> materialidadesEspecificas,
		BigDecimal rangoDesempenoMin,
		BigDecimal rangoDesempenoMax,
		BigDecimal porcentajeDesempeno,
		BigDecimal valorDesempenoCalculado,
		BigDecimal valorDesempenoRedondeado,
		BigDecimal resultadoNormalizado,
		BigDecimal resultadoNormalizadoDesempeno,
		/** Para el bloqueo optimista: se devuelve tal cual en el próximo PUT. {@code null} sin fila todavía. */
		OffsetDateTime version) {

	public static MaterialidadResponse vacio() {
		// 20 componentes: empresaPie, los 10 montos/porcentajes hasta la base de la específica, la lista, y los 8
		// restantes hasta la versión. La lista va vacía y no en null: quien la recorra no tiene que preguntar.
		return new MaterialidadResponse(
				false, null, null, null, null, null, null, null, null, null, null,
				List.of(),
				null, null, null, null, null, null, null, null);
	}
}
