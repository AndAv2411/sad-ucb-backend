package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record MuestreoConfiguracionResponse(
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		BigDecimal valorMonetarioPoblacion,
		BigDecimal materialidadEjecucion,
		String factorConfianza,
		String justificacionFactorConfianza,
		String desviacionesEsperadas,
		RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
		String reduccionRiesgoPruebasControles,
		String reduccionRiesgoOtrosProcedimientos,
		BigDecimal intervaloMuestreoCalculado,
		Integer tamanoMuestra,
		/** Para el bloqueo optimista: se devuelve tal cual en el próximo PUT. {@code null} sin fila todavía. */
		OffsetDateTime version) {

	public static MuestreoConfiguracionResponse vacio() {
		return new MuestreoConfiguracionResponse(
				null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}
}
