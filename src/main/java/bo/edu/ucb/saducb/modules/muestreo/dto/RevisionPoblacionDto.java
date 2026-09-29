package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.util.List;

/**
 * Lo que la revisión aritmética encontró en la población importada.
 *
 * <p>Se calcula al vuelo, no se guarda: es función pura de los saldos y de la configuración. Si mañana
 * cambia la materialidad, los candidatos cambian solos — guardarlos repetiría el problema de los derivados
 * que quedan desincronizados (mismo criterio que la V19 y que el cálculo del muestreo).
 *
 * @param intervalo el intervalo con el que se comparó, o {@code null} si el cuestionario está incompleto y
 *     por lo tanto esa regla no se pudo aplicar. Va en la respuesta para que la pantalla pueda decir contra
 *     qué se comparó en vez de mostrar un motivo sin referencia.
 * @param materialidadEjecucion ídem, para la otra regla que usa un umbral del modelo.
 * @param revisados cuántos elementos se miraron, para que "3 candidatos" tenga denominador.
 * @param importesSinCentavos observación agregada, no un motivo por elemento. Se probó como motivo contra la
 *     planilla real de la cátedra y marcaba 93 de 462 filas, ahogando a los 11 candidatos de verdad: un
 *     importe redondo solo dice algo cuando los redondos son raros. Ver RevisionAritmeticaPoblacion.
 */
public record RevisionPoblacionDto(
		java.math.BigDecimal intervalo,
		java.math.BigDecimal materialidadEjecucion,
		int revisados,
		int importesSinCentavos,
		List<CandidatoRevisionDto> candidatos) {
}
