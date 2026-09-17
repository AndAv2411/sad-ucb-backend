package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * {@code version}: la que devolvió el último GET/PUT. Si no coincide con la actual → 409 "Conflicto de edición" sin
 * escribir nada. {@code null} no compara. Ojo: la fila de muestreo también cambia al subir la población y al
 * ejecutar, así que cualquiera de esas acciones de otra persona cuenta como conflicto — a propósito: cambian los
 * datos sobre los que se está configurando.
 */
public record MuestreoConfiguracionRequest(
		BigDecimal valorMonetarioPoblacion,
		BigDecimal materialidadEjecucion,
		@Size(max = 20) String factorConfianza,
		String justificacionFactorConfianza,
		@Size(max = 60) String desviacionesEsperadas,
		RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
		@Size(max = 60) String reduccionRiesgoPruebasControles,
		@Size(max = 60) String reduccionRiesgoOtrosProcedimientos,
		OffsetDateTime version) {
}
