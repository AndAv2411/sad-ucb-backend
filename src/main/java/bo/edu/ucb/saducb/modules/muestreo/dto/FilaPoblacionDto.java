package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

/** Una fila de población ya mapeada a los 4 campos del esquema, lista para persistir. */
/**
 * Un registro leído del Excel: los cuatro datos que usa el sistema y, desde el 2026-10-01, la fila completa
 * ({@code datos}: una entrada por columna, número o texto tal como se ve, {@code null} si la celda está vacía).
 */
public record FilaPoblacionDto(Long numeroFila, String codigo, String cliente, BigDecimal saldo, List<Object> datos) {
}
