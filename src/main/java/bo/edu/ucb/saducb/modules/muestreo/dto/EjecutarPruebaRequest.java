package bo.edu.ucb.saducb.modules.muestreo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * La semilla de un sorteo de prueba (B6). {@code null}: la genera el sistema. Mismo tope que la principal (2^53 − 1),
 * para que no pierda cifras al pasar por JavaScript.
 */
public record EjecutarPruebaRequest(@PositiveOrZero @Max(9_007_199_254_740_991L) Long semilla) {
}
