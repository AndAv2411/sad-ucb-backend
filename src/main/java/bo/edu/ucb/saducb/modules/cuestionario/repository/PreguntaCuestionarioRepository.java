package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PreguntaCuestionarioRepository extends JpaRepository<PreguntaCuestionario, Long> {

	List<PreguntaCuestionario> findByFaseIdOrderByCreadoEnAscIdAsc(Long faseId);

	List<PreguntaCuestionario> findByFaseIdAndEstadoOrderByCreadoEnAscIdAsc(Long faseId, EstadoPregunta estado);

	long countByCicloId(Long cicloId);

	/**
	 * En el orden del cuestionario (V61): agrupadas por ciclo (las sin ciclo al final, como en la pantalla) y, dentro de
	 * cada uno, por su orden, con el id de desempate. Así los ciclos no se mezclan aunque cada uno empiece en 1.
	 */
	@Query("select p from PreguntaCuestionario p where p.faseId = :faseId "
			+ "order by p.cicloId asc nulls last, p.orden asc, p.id asc")
	List<PreguntaCuestionario> enOrden(@Param("faseId") Long faseId);

	@Query("select p from PreguntaCuestionario p where p.faseId = :faseId and p.estado = :estado "
			+ "order by p.cicloId asc nulls last, p.orden asc, p.id asc")
	List<PreguntaCuestionario> enOrdenConEstado(@Param("faseId") Long faseId, @Param("estado") EstadoPregunta estado);

	long countBySeccionId(Long seccionId);

	/** El mayor orden de las preguntas de un ciclo (o de las sin ciclo), 0 si no hay ninguna. */
	@Query("select coalesce(max(p.orden), 0) from PreguntaCuestionario p where p.faseId = :faseId "
			+ "and ((:cicloId is null and p.cicloId is null) or p.cicloId = :cicloId)")
	int maximoOrden(@Param("faseId") Long faseId, @Param("cicloId") Long cicloId);

	/** Mover una pregunta no es editarla: sin tocar {@code actualizado_en}, que es su versión (ni su revisión). */
	@Modifying
	@Query("update PreguntaCuestionario p set p.orden = :orden, p.seccionId = :seccionId where p.id = :id")
	void moverA(@Param("id") Long id, @Param("orden") int orden, @Param("seccionId") Long seccionId);
}
