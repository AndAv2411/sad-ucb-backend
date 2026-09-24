package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * El cuestionario de muestreo de la NIA 530. Cuatro decisiones del auditor y nada mas: todo lo demas -el factor de
 * confiabilidad, el intervalo, el tamano, el valor de la poblacion- lo deriva el sistema (ver ModeloMuestreoMum).
 *
 * <p>{@code version}: la que devolvio el ultimo GET/PUT. Si no coincide con la actual, 409 "Conflicto de edicion"
 * sin escribir nada. {@code null} no compara. Ojo: la fila de muestreo tambien cambia al subir la poblacion y al
 * ejecutar, asi que cualquiera de esas acciones de otra persona cuenta como conflicto -a proposito: cambian los
 * datos sobre los que se esta configurando-.
 *
 * @param materialidadEjecucion el error tolerable. Normalmente la que se fijo en 4.1.
 * @param incorreccionEsperada lo que el auditor espera encontrar mal en la poblacion. Omitirla es esperar cero.
 * @param riesgoIncorreccionMaterial normalmente copiado de la matriz de 4.3.
 * @param otrosProcedimientosSustantivos si hay revision analitica u otra prueba sustantiva sobre la misma
 *     afirmacion. Omitirlo -o mandarlo null- es decir que no: el muestreo carga solo con toda la evidencia, que
 *     es lo conservador. Es Boolean y no boolean porque Jackson 3 rechaza la peticion entera si un primitivo
 *     falta en el JSON, y este campo es justamente el que el frontend puede no mandar.
 * @param justificacion el juicio profesional detras del cuestionario, para el papel de trabajo.
 */
public record MuestreoConfiguracionRequest(
		/**
		 * La ficha de la prueba (2026-09-23): las siete respuestas que describen QUÉ prueba es, tomadas del papel
		 * de trabajo de la cátedra. Antes caían todas en {@code justificacion}, que quedó de cajón de sastre.
		 * Todas opcionales: la sub-fase se puede ir llenando de a poco.
		 */
		@Positive BigDecimal materialidadEjecucion,
		@PositiveOrZero BigDecimal incorreccionEsperada,
		RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
		Boolean otrosProcedimientosSustantivos,
		@Size(max = 5000) String finalidadPrueba,
		@Size(max = 5000) String cuentaExaminada,
		@Size(max = 5000) String objetivoPrueba,
		@Size(max = 5000) String poblacionProbada,
		@Size(max = 5000) String unidadMuestreo,
		@Size(max = 5000) String procedimiento,
		@Size(max = 5000) String definicionError,
		String justificacion,
		OffsetDateTime version) {
}
