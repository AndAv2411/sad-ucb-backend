package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * La pantalla de configuracion entera, en tres bloques: la poblacion que se importo, lo que contesto el auditor, y
 * lo que sale de ahi.
 *
 * @param valorPartidasEspecificas suma de los saldos positivos marcados como partida especifica. Se examinan al
 *     100 %, no son muestreo y sus resultados no se proyectan.
 * @param valorPoblacionSujetaAMuestreo el resto de los saldos positivos: la poblacion que si se muestrea. Sobre
 *     este valor se calcula el tamano. Los saldos negativos y en cero quedan afuera de los dos.
 * @param calculo como sale el tamano de la muestra. {@code null} mientras el cuestionario este incompleto.
 * @param ejecucion la corrida ya ejecutada. {@code null} si no se ejecuto ninguna todavia.
 * @param version para el bloqueo optimista: se devuelve tal cual en el proximo PUT. {@code null} sin fila todavia.
 */
public record MuestreoConfiguracionResponse(
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		BigDecimal valorPartidasEspecificas,
		BigDecimal valorPoblacionSujetaAMuestreo,
		BigDecimal materialidadEjecucion,
		BigDecimal incorreccionEsperada,
		RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
		boolean otrosProcedimientosSustantivos,
		String finalidadPrueba,
		String cuentaExaminada,
		String objetivoPrueba,
		String poblacionProbada,
		String unidadMuestreo,
		String procedimiento,
		String definicionError,
		String justificacion,
		CalculoMuestreoDto calculo,
		EjecucionMuestreoDto ejecucion,
		OffsetDateTime version) {

	public static MuestreoConfiguracionResponse vacio() {
		return new MuestreoConfiguracionResponse(
				null, null, null, null, null, null, null, null, false,
				null, null, null, null, null, null, null,
				null, null, null, null);
	}
}
