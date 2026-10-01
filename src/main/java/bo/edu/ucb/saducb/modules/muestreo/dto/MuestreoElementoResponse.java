package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import java.math.BigDecimal;

/** Un registro de la muestra. {@code posicion} es el número de registro; {@code numeroRegistro}, el n.º del Excel. */
public record MuestreoElementoResponse(
		Long id,
		TipoMuestreoElemento tipo,
		Integer posicion,
		Integer numeroRegistro,
		String codigo,
		String cliente,
		BigDecimal saldo) {

	public static MuestreoElementoResponse desde(MuestreoElemento e) {
		return new MuestreoElementoResponse(
				e.getId(), e.getTipo(), e.getPosicion(), e.getNumeroRegistro(), e.getCodigo(), e.getCliente(), e.getSaldo());
	}
}
