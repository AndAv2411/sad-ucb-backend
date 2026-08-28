package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record MuestreoConfiguracionRequest(
		BigDecimal valorMonetarioPoblacion,
		BigDecimal materialidadEjecucion,
		@Size(max = 20) String factorConfianza,
		String justificacionFactorConfianza,
		@Size(max = 60) String desviacionesEsperadas,
		RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
		@Size(max = 60) String reduccionRiesgoPruebasControles,
		@Size(max = 60) String reduccionRiesgoOtrosProcedimientos) {
}
