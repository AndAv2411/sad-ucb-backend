package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Un elemento de la población que conviene mirar antes de sortear, con el motivo por el que aparece.
 *
 * <p><b>Esto no es la IA.</b> Son seis reglas aritméticas, y los umbrales que usan salen del propio modelo
 * (el intervalo de muestreo, la materialidad de ejecución) o de hechos sin umbral (un saldo negativo es
 * negativo). La bandera {@code candidato_ia} de {@code poblacion_elemento} es otra cosa y no se toca acá.
 *
 * <p><b>Señala, no marca.</b> Quien decide si una partida es específica sigue siendo el auditor:
 * {@code POST /partidas-especificas} es una acción aparte y deliberada.
 *
 * @param motivos por qué aparece. Un mismo elemento puede tener varios (grande y además repetido).
 */
public record CandidatoRevisionDto(
		Long poblacionElementoId,
		Integer numeroFila,
		String codigo,
		String cliente,
		BigDecimal saldo,
		boolean yaSeleccionado,
		List<String> motivos) {
}
