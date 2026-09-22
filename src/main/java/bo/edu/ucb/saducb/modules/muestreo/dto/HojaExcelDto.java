package bo.edu.ucb.saducb.modules.muestreo.dto;

/**
 * Una hoja visible del Excel de población. {@code indice} es la posición en el libro (0-based), contando también las
 * hojas ocultas: es lo que se manda de vuelta como {@code hoja}, y así no hay ambigüedad aunque haya ocultas en medio.
 */
public record HojaExcelDto(int indice, String nombre) {
}
