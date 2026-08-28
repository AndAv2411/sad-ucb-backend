package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.util.List;

/** Una fila cruda de la vista previa del Excel, sin ningún mapeo de columnas aplicado todavía. */
public record FilaPreviewDto(int numeroFilaExcel, List<String> celdas) {
}
