package bo.edu.ucb.saducb.modules.muestreo.dto;

/**
 * Una columna de la población que se puede ordenar o filtrar (2026-10-02, B6). {@code sqlFijo} es una columna real de
 * la tabla, de una lista fija ({@code FiltrosDePoblacion.columna}) y nunca lo que escribió el usuario;
 * {@code indiceDatos}, la posición en el JSONB {@code datos} de una columna del Excel. Una de las dos.
 */
public record ColumnaFiltrable(String clave, String titulo, String sqlFijo, Integer indiceDatos, boolean numerica) {
}
