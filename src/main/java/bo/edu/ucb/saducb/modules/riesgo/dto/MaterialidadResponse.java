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
		/** V68 (NIA 320). */
		String justificacion,
		/** V68 (NIA 450): fracción de la materialidad global. */
		BigDecimal porcentajeInsignificante,
		/** V68: el umbral de errores claramente insignificantes. */
		BigDecimal valorInsignificante,
		/** Para el bloqueo optimista: se devuelve tal cual en el próximo PUT. {@code null} sin fila todavía. */
		OffsetDateTime version) {

	public static MaterialidadResponse vacio() {
		// 23 componentes: empresaPie, los 10 montos/porcentajes hasta la base de la específica, la lista, y los 11
		// restantes hasta la versión. La lista va vacía y no en null: quien la recorra no tiene que preguntar.
		return new MaterialidadResponse(
				false, null, null, null, null, null, null, null, null, null, null,
				List.of(),
				null, null, null, null, null, null, null, null, null, null, null);
	}
}
