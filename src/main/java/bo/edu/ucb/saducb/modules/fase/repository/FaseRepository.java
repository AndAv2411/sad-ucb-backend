package bo.edu.ucb.saducb.modules.fase.repository;

import bo.edu.ucb.saducb.modules.fase.dto.ProgresoFases;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FaseRepository extends JpaRepository<Fase, Long> {

	List<Fase> findByProyectoIdOrderByOrden(Long proyectoId);

	boolean existsByProyectoIdAndEstado(Long proyectoId, EstadoFase estado);

	/**
	 * Las sub-fases anteriores a una dada que siguen en "Por iniciar". {@code estado IS NULL} es "Por iniciar": no es
	 * un cuarto valor del enum, es la ausencia de estado (HANDOFF.md, el enum de 3 valores).
	 */
	List<Fase> findByProyectoIdAndOrdenLessThanAndEstadoIsNullOrderByOrden(Long proyectoId, short orden);

	@Query(
			"""
			SELECT new bo.edu.ucb.saducb.modules.fase.dto.ProgresoFases(
				f.proyectoId,
				COUNT(f),
				SUM(CASE WHEN f.estado = bo.edu.ucb.saducb.modules.fase.entity.EstadoFase.APROBADO THEN 1L ELSE 0L END),
				SUM(CASE WHEN f.estado IS NOT NULL THEN 1L ELSE 0L END))
			FROM Fase f
			WHERE f.proyectoId IN :proyectoIds
			GROUP BY f.proyectoId
			""")
	List<ProgresoFases> contarProgreso(@Param("proyectoIds") Collection<Long> proyectoIds);

	/**
	 * Progreso de varios proyectos en una consulta, para el listado y el panel: sin esto habría que pedir el índice
	 * de fases de cada proyecto por separado. Un proyecto sin fases (no debería existir: se siembran al crearlo)
	 * simplemente no aparece en el mapa.
	 */
	default Map<Long, ProgresoFases> progresoPorProyecto(Collection<Long> proyectoIds) {
		if (proyectoIds.isEmpty()) {
			return Map.of();
		}
		return contarProgreso(proyectoIds).stream()
				.collect(Collectors.toMap(ProgresoFases::proyectoId, Function.identity()));
	}
}
