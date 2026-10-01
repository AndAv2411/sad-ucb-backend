package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;

/** Un registro de la población. {@code posicion} es el número de registro (1..N); {@code numeroFila}, el del Excel. */
public record PoblacionElementoResponse(
		Long id, Integer posicion, Integer numeroFila, String codigo, String cliente, BigDecimal saldo, boolean seleccionado) {

	public static PoblacionElementoResponse desde(PoblacionElemento e) {
		return new PoblacionElementoResponse(
				e.getId(), e.getPosicion(), e.getNumeroFila(), e.getCodigo(), e.getCliente(), e.getSaldo(), e.isSeleccionado());
	}
}
