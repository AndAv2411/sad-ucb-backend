package bo.edu.ucb.saducb.modules.riesgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Los topes salen de las columnas de {@code materialidad} (2026-09-22). Sin ellos, un negativo daba una materialidad
 * negativa sin ningún error, y un valor que no entraba en la columna daba un 500 al insertar:
 * <ul>
 *   <li>montos: {@code NUMERIC(14,2)}, hasta 999.999.999.999,99;
 *   <li>{@code rangoPieMin/Max} y {@code rangoDesempenoMin/Max}: {@code NUMERIC(5,2)} y están en <b>puntos
 *       porcentuales</b> (3,00 = 3 %), así que hasta 100;
 *   <li>porcentajes seleccionado y de desempeño: {@code NUMERIC(5,4)} y van en <b>fracción</b> (0,05 = 5 %), así que
 *       hasta 1.
 * </ul>
 * El frontend ya acota lo mismo (0 a 100 %, sin negativos) en {@code schemas/materialidad.ts}.
 *
 * <p>{@code resultadoNormalizado} y {@code resultadoNormalizadoDesempeno} (V35): un dato que escribe el auditor
 * junto a cada materialidad. Puede ser negativo (una pérdida) y no entra en ningún cálculo.
 *
 * <p>{@code justificacion} y {@code porcentajeInsignificante} (V68, NIA 320 y 450): opcionales. El porcentaje va en
 * fracción, como los demás, y el servicio exige que esté entre 1 % y 5 %.
 *
 * <p>{@code version}: la que devolvió el último GET/PUT. Si no coincide con la actual → 409 "Conflicto de edición" sin
 * escribir nada. {@code null} no compara (primer guardado, o cliente que no la conoce).
 */
public record MaterialidadRequest(
		boolean empresaPie,
		@Size(max = 60) String puntoReferencia,
		@DecimalMin("0") @DecimalMax(MAX_MONTO) BigDecimal valorBase,
		@DecimalMin("0") @DecimalMax("100") BigDecimal rangoPieMin,
		@DecimalMin("0") @DecimalMax("100") BigDecimal rangoPieMax,
		@DecimalMin("0") @DecimalMax("1") BigDecimal porcentajeSeleccionado,
		@DecimalMin("0") @DecimalMax(MAX_MONTO) BigDecimal valorRedondeado,
		@DecimalMin("0") @DecimalMax(MAX_MONTO) BigDecimal baseMaterialidadEspecifica,
		@Valid List<MaterialidadEspecificaDto> materialidadesEspecificas,
		@DecimalMin("0") @DecimalMax("100") BigDecimal rangoDesempenoMin,
		@DecimalMin("0") @DecimalMax("100") BigDecimal rangoDesempenoMax,
		@DecimalMin("0") @DecimalMax("1") BigDecimal porcentajeDesempeno,
		@DecimalMin("0") @DecimalMax(MAX_MONTO) BigDecimal valorDesempenoRedondeado,
		@DecimalMin("-" + MAX_MONTO) @DecimalMax(MAX_MONTO) BigDecimal resultadoNormalizado,
		@DecimalMin("-" + MAX_MONTO) @DecimalMax(MAX_MONTO) BigDecimal resultadoNormalizadoDesempeno,
		@Size(max = MAX_TEXTO_LARGO) String justificacion,
		@DecimalMin("0") @DecimalMax("1") BigDecimal porcentajeInsignificante,
		OffsetDateTime version) {

	/** Máximo de {@code NUMERIC(14,2)}. Va como constante para que las tres columnas de monto digan lo mismo. */
	static final String MAX_MONTO = "999999999999.99";
}
