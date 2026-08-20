package bo.edu.ucb.saducb.modules.dashboard.dto;

import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoListItemResponse;
import java.util.List;
import java.util.Map;

public record DashboardResponse(
		List<ProyectoListItemResponse> proyectosRecientes,
		Map<String, Long> contadoresPorEstado,
		long notificacionesNoLeidas) {
}
