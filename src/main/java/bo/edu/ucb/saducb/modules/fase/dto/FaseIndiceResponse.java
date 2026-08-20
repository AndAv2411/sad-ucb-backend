package bo.edu.ucb.saducb.modules.fase.dto;

import java.util.List;

public record FaseIndiceResponse(
		short fasePadre, String nombreFasePadre, int progresoPorcentaje, List<FaseResumenResponse> fases) {
}
