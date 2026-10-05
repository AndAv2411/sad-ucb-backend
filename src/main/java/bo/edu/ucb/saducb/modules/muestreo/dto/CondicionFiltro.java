package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;

/**
 * Un filtro de la población ya validado (2026-10-02, B6): el valor va como texto (en minúsculas) o como número, según
 * el modo y la columna; el otro, en {@code null}.
 */
public record CondicionFiltro(ColumnaFiltrable columna, ModoFiltroPoblacion modo, String texto, BigDecimal numero) {
}
