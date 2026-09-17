package bo.edu.ucb.saducb.modules.riesgo.entity;

/**
 * Nivel de cada componente del riesgo de auditoría: inherente, de control, de incorrección material y de detección.
 *
 * <p>Mismo vocabulario que {@code muestreo.RiesgoIncorreccionMaterial} <b>a propósito</b>, pero enum aparte: son
 * campos distintos de sub-fases distintas, y el auditor copia el nivel de 4.3 al cuestionario de muestreo de 4.2
 * cuando quiere. Compartir el enum ataría el vocabulario de la matriz de riesgos a un cambio del módulo de muestreo,
 * y haría que riesgo dependa de muestreo, que es la dirección equivocada.
 */
public enum NivelRiesgo {
	ALTO,
	MODERADO,
	BAJO
}
