package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.common.audit.TieneProyectoId;
import java.util.List;

/**
 * Resultado de un recordatorio de un revisor al equipo operativo.
 *
 * @param fasesPendientes los códigos de las sub-fases que el equipo todavía tiene que preparar (por iniciar u
 *     observadas); vacío si no había ninguna, y entonces no se avisó a nadie
 * @param avisados a cuántos operativos les llegó la notificación
 */
public record RecordatorioResponse(Long proyectoId, List<String> fasesPendientes, int avisados)
		implements TieneProyectoId {

	@Override
	public Long getProyectoId() {
		return proyectoId;
	}
}
