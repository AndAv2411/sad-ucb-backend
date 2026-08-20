package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;

public record FaseResumenResponse(Long id, String codigo, String nombre, short fasePadre, short orden, EstadoFase estado) {

	public static FaseResumenResponse desde(Fase fase) {
		return new FaseResumenResponse(
				fase.getId(), fase.getCodigo(), fase.getNombre(), fase.getFasePadre(), fase.getOrden(), fase.getEstado());
	}
}
