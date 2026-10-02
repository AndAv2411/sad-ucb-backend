package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import java.math.BigDecimal;
import java.util.List;

/** Un registro de la muestra. {@code posicion} es el número de registro; {@code numeroRegistro}, el n.º del Excel. */
public record MuestreoElementoResponse(
		Long id,
		TipoMuestreoElemento tipo,
		Integer posicion,
		Long numeroRegistro,
		String codigo,
		String cliente,
		BigDecimal saldo,
		/** La fila completa del Excel de este registro (V42); {@code null} si la población se importó antes. */
		List<Object> datos) {

	public static MuestreoElementoResponse desde(MuestreoElemento e, List<Object> datos) {
		return new MuestreoElementoResponse(
				e.getId(),
				e.getTipo(),
				e.getPosicion(),
				e.getNumeroRegistro(),
				e.getCodigo(),
				e.getCliente(),
				e.getSaldo(),
				datos);
	}
}
