package bo.edu.ucb.saducb.modules.muestreo.dto;

/**
 * Un saldo que no es un monto («N/A», «s/d», «#DIV/0!»): el registro entra sin saldo y se avisa con su fila del Excel y
 * lo que decía la celda (decisión del autor, 2026-10-09; antes rechazaba el archivo entero).
 */
public record SaldoIlegible(int fila, String valor) {
}
