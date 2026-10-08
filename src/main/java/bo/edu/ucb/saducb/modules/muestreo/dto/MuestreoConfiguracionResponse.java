package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Un muestreo entero, en tres bloques: la población importada, la ficha y los parámetros del auditor, y el sorteo
 * vigente.
 *
 * @param partidasEspecificas cuántos registros marcó el auditor: se examinan enteros y no entran al sorteo
 * @param registrosElegibles cuántos registros pueden salir con el rango actual, sin las partidas específicas
 * @param ejecutadoEn no nulo si hay un sorteo vigente para estos datos y estos parámetros
 * @param elementosSorteados cuántos salieron en ese sorteo (con duplicados, un registro repetido cuenta cada vez)
 */
public record MuestreoConfiguracionResponse(
		Long id,
		Long faseId,
		String nombre,
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		int partidasEspecificas,
		String finalidadPrueba,
		String cuentaExaminada,
		String objetivoPrueba,
		String poblacionProbada,
		String unidadMuestreo,
		String procedimiento,
		String definicionError,
		String justificacion,
		Integer tamanoMuestra,
		Long semilla,
		Integer registroDesde,
		Integer registroHasta,
		boolean permitirDuplicados,
		int registrosElegibles,
		/**
		 * Las posiciones de las partidas específicas (2026-10-08): la pantalla estima con ellas cuántos pueden salir con
		 * un rango que todavía no se guardó. Antes restaba todas, aunque estuvieran fuera del rango.
		 */
		List<Integer> posicionesPartidas,
		OffsetDateTime ejecutadoEn,
		int elementosSorteados,
		OffsetDateTime version) {
}
