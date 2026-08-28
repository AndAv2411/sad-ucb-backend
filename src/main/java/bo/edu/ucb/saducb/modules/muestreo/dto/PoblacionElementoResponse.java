package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;

public record PoblacionElementoResponse(
		Long id, Integer numeroFila, String codigo, String cliente, BigDecimal saldo, boolean seleccionado) {

	public static PoblacionElementoResponse desde(PoblacionElemento e) {
		return new PoblacionElementoResponse(
				e.getId(), e.getNumeroFila(), e.getCodigo(), e.getCliente(), e.getSaldo(), e.isSeleccionado());
	}
}
