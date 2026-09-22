package bo.edu.ucb.saducb.modules.muestreo.dto;

/**
 * Una fila del Excel que **no se importó** por no tener saldo (2026-09-22). Se devuelve para que el auditor sepa qué
 * cliente quedó afuera y lo revise en el archivo: omitirla en silencio sería perder un dato de la población.
 */
public record FilaOmitidaDto(int filaExcel, Integer numeroRegistro, String cliente) {
}
