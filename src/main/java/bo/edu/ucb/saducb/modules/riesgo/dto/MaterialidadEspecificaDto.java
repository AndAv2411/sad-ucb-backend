package bo.edu.ucb.saducb.modules.riesgo.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Una cuenta con materialidad específica, de ida y de vuelta.
 *
 * @param saldo el saldo de la cuenta. 200 es el largo de {@code materialidad_especifica.cuenta} (V30).
 * @param resultadoNormalizado un dato que escribe el auditor (V35); puede ser negativo y no entra en el cálculo
 * @param materialidad lo que sale de {@code materialidad de desempeño x raiz(saldo / base)}. **Solo de
 *     vuelta**: el servidor la calcula y lo que mande el cliente se ignora. Es {@code null} mientras falte la
 *     materialidad de desempeño o la base, que es cuando no hay nada que calcular.
 */
public record MaterialidadEspecificaDto(
		@NotBlank @Size(max = 200) String cuenta,
		@NotNull @PositiveOrZero @DecimalMax(value = "99999999999999.99", message = "no puede superar 99.999.999.999.999,99") BigDecimal saldo,
		short orden,
		@DecimalMin("-99999999999999.99") @DecimalMax("99999999999999.99") BigDecimal resultadoNormalizado,
		BigDecimal materialidad) {

	/** Para construirla de ida, sin el derivado. */
	public MaterialidadEspecificaDto(String cuenta, BigDecimal saldo, short orden) {
		this(cuenta, saldo, orden, null, null);
	}
}
