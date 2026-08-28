package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;

/** Una fila de población ya mapeada a los 4 campos del esquema, lista para persistir. */
public record FilaPoblacionDto(Integer numeroFila, String codigo, String cliente, BigDecimal saldo) {
}
