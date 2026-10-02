package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.util.List;

/** Un registro de la población. {@code posicion} es el número de registro (1..N); {@code numeroFila}, el del Excel. */
public record PoblacionElementoResponse(
		Long id,
		Integer posicion,
		Long numeroFila,
		String codigo,
		String cliente,
		BigDecimal saldo,
		boolean seleccionado,
		/** La fila completa del Excel (V42); {@code null} si se importó antes. */
		List<Object> datos) {

	public static PoblacionElementoResponse desde(PoblacionElemento e) {
		return new PoblacionElementoResponse(
				e.getId(),
				e.getPosicion(),
				e.getNumeroFila(),
				e.getCodigo(),
				e.getCliente(),
				e.getSaldo(),
				e.isSeleccionado(),
				e.getDatos());
	}
}
