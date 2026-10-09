package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Lo que se sabe del archivo recién importado. Los avisos no se guardan: se muestran una vez, al importar; el detalle
 * de cada registro está en las observaciones descargables.
 *
 * @param sinSaldo registros importados sin saldo (desde V39 se importan; antes se dejaban afuera)
 * @param filasNoDatos filas del Excel (1-based) que se saltaron por no ser un registro: totales, subtotales
 */
public record PoblacionResumenResponse(
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		int sinSaldo,
		List<Integer> filasNoDatos,
		int saldosNegativos,
		int saldosEnCero,
		// V42: lo que hay que avisar al importar una población de cualquier tipo.
		List<Integer> filasTotales,
		List<Integer> filasOcultas,
		int valoresRecortados,
		int celdasCompletadas,
		// 2026-10-08: notas o firmas al pie de la tabla, saltadas.
		List<Integer> filasNotas,
		// 2026-10-09: saldos que no son un monto («N/A»); esos registros entraron sin saldo (también cuentan en sinSaldo).
		List<SaldoIlegible> saldosIlegibles) {
}
