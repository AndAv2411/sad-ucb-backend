package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import java.math.BigDecimal;

public record MuestreoElementoResponse(
		Long id, TipoMuestreoElemento tipo, Integer numeroRegistro, String cliente, BigDecimal saldo) {

	public static MuestreoElementoResponse desde(MuestreoElemento e) {
		return new MuestreoElementoResponse(e.getId(), e.getTipo(), e.getNumeroRegistro(), e.getCliente(), e.getSaldo());
	}
}
