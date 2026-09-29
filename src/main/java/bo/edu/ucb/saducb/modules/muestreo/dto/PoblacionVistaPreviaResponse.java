package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.util.List;

/**
 * Vista previa del Excel de población.
 *
 * <p>{@code desdeFila}, {@code hastaFila} y {@code totalFilas} son 1-based y acotan la tanda devuelta
 * (2026-09-24): con ellos el cliente sabe si quedan más filas por mirar para encontrar el encabezado.
 *
 * <p>{@code hojas} son las hojas **visibles** del libro (desde el 2026-09-22): si hay más de una, el usuario elige en
 * cuál está la población. {@code hoja} es la que se previsualizó, y la que hay que mandar al importar para que se lea
 * la misma.
 */
public record PoblacionVistaPreviaResponse(
		List<HojaExcelDto> hojas, int hoja, List<FilaPreviewDto> filas, int desdeFila, int hastaFila, int totalFilas) {
}
