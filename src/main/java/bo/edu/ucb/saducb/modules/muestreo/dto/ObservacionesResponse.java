package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * El resumen de las observaciones sobre la población, para la pantalla: cuántos registros cumple cada regla. El
 * detalle registro por registro se descarga en .txt (pedido de auditoría, 2026-09-30).
 *
 * @param materialidadEjecucion la de 4.1 que usó la regla de materialidad; {@code null} si no está y no se aplicó
 */
public record ObservacionesResponse(
		BigDecimal materialidadEjecucion, int registros, List<Grupo> grupos, int importesSinCentavos) {

	/** @param yaEspecificas cuántos de esos ya están marcados como partida específica */
	public record Grupo(String clave, String titulo, String sugerencia, int cantidad, int yaEspecificas) {
	}
}
