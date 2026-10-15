package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CuestionarioSeccionRepository extends JpaRepository<CuestionarioSeccion, Long> {

	List<CuestionarioSeccion> findByFaseIdOrderByOrdenAscIdAsc(Long faseId);

	/** El mayor orden de las secciones de un ciclo (o de las sin ciclo), 0 si no hay ninguna. */
	@Query("select coalesce(max(s.orden), 0) from CuestionarioSeccion s where s.faseId = :faseId "
			+ "and ((:cicloId is null and s.cicloId is null) or s.cicloId = :cicloId)")
	int maximoOrden(@Param("faseId") Long faseId, @Param("cicloId") Long cicloId);

	/** Mover una sección no es editarla: sin tocar {@code actualizado_en}, que es su versión. */
	@Modifying
	@Query("update CuestionarioSeccion s set s.orden = :orden where s.id = :id")
	void moverA(@Param("id") Long id, @Param("orden") int orden);
}
