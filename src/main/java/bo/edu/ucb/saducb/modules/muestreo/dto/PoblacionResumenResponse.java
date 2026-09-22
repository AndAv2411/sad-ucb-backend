package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Respuesta de POST /muestreo/poblacion: lo que se pudo determinar del archivo recién importado.
 *
 * <p>Los avisos (2026-09-22) no se guardan: son para mostrarlos una vez, al importar.
 *
 * @param omitidasSinSaldo filas de clientes que se dejaron afuera por no tener saldo.
 * @param filasNoDatos filas del Excel (1-based) que se saltaron por no ser un cliente —ni número, ni código, ni
 *     cliente—: típicamente la de totales o un subtotal.
 * @param saldosNegativos se importaron y suman al total, pero **no entran a la muestra**: ni al sorteo (MUM muestrea
 *     unidades monetarias positivas) ni como partida específica ({@code ejecutar} también las filtra). En cuentas por
 *     cobrar son saldos acreedores, que se revisan aparte.
 * @param saldosEnCero igual que los negativos: se importan, no entran a la muestra.
 */
public record PoblacionResumenResponse(
		String poblacionNombre,
		Integer totalRegistrosPoblacion,
		BigDecimal totalMontoPoblacion,
		List<FilaOmitidaDto> omitidasSinSaldo,
		List<Integer> filasNoDatos,
		int saldosNegativos,
		int saldosEnCero) {
}
