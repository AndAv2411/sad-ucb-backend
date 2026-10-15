package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import java.time.OffsetDateTime;

/** Una sección del cuestionario de la 3.1 (V61). {@code version} va en el próximo renombrado. */
public record SeccionCuestionarioResponse(
		Long id, Long faseId, Long cicloId, String nombre, int orden, OffsetDateTime version) {

	public static SeccionCuestionarioResponse desde(CuestionarioSeccion s) {
		return new SeccionCuestionarioResponse(
				s.getId(), s.getFaseId(), s.getCicloId(), s.getNombre(), s.getOrden(), s.getActualizadoEn());
	}
}
