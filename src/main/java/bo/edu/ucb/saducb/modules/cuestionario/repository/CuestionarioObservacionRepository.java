package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioObservacion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CuestionarioObservacionRepository extends JpaRepository<CuestionarioObservacion, Long> {

	List<CuestionarioObservacion> findByFaseId(Long faseId);

	/** La de un grupo; ciclo y sección pueden ser null (sin ciclo, sin sección). */
	@Query("select o from CuestionarioObservacion o where o.faseId = :faseId "
			+ "and ((:cicloId is null and o.cicloId is null) or o.cicloId = :cicloId) "
			+ "and ((:seccionId is null and o.seccionId is null) or o.seccionId = :seccionId)")
	Optional<CuestionarioObservacion> delGrupo(
			@Param("faseId") Long faseId, @Param("cicloId") Long cicloId, @Param("seccionId") Long seccionId);

	boolean existsBySeccionId(Long seccionId);
}
