package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.util.List;

/**
 * Vista previa del Excel de población.
 *
 * <p>{@code hojas} son las hojas **visibles** del libro (desde el 2026-09-22): si hay más de una, el usuario elige en
 * cuál está la población. {@code hoja} es la que se previsualizó, y la que hay que mandar al importar para que se lea
 * la misma.
 */
public record PoblacionVistaPreviaResponse(List<HojaExcelDto> hojas, int hoja, List<FilaPreviewDto> filas) {
}
