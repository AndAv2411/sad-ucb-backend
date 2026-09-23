package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;

/**
 * La corrida que ya se ejecuto. {@code null} mientras no se haya ejecutado ninguna, y vuelve a null en cuanto
 * cambia el cuestionario, se importa otra poblacion o se tocan las partidas especificas: esa muestra dejo de
 * corresponder a estos datos.
 *
 * <p>Solo dos campos, porque solo dos hacen falta: el intervalo y el tamano de la corrida son los mismos que trae
 * {@link CalculoMuestreoDto} -mientras hay corrida, lo ejecutado y lo calculado coinciden por construccion-.
 *
 * @param arranqueAleatorio la unidad monetaria donde empezo el recorrido. Va en el papel de trabajo: con el, el
 *     intervalo y la poblacion ordenada por numero de fila, cualquiera reconstruye la misma muestra (NIA 230).
 * @param elementosSeleccionados cuantas filas salieron sorteadas. Puede ser menor que el tamano de muestra: un
 *     saldo mayor al intervalo cubre varias posiciones y se examina una sola vez. No incluye las partidas
 *     especificas, que no se sortearon.
 */
public record EjecucionMuestreoDto(BigDecimal arranqueAleatorio, int elementosSeleccionados) {
}
