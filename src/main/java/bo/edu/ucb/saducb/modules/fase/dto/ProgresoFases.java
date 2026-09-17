package bo.edu.ucb.saducb.modules.fase.dto;

/**
 * Cuántas sub-fases tiene un proyecto, cuántas están aprobadas y cuántas se iniciaron ({@code estado != null}).
 * Lo arma {@code FaseRepository.contarProgreso} en una sola consulta para toda una página de proyectos.
 */
public record ProgresoFases(Long proyectoId, Long total, Long aprobadas, Long iniciadas) {

	public static ProgresoFases vacio(Long proyectoId) {
		return new ProgresoFases(proyectoId, 0L, 0L, 0L);
	}
}
