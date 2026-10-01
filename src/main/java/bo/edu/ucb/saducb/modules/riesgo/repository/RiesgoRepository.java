package bo.edu.ucb.saducb.modules.riesgo.repository;

import bo.edu.ucb.saducb.modules.riesgo.dto.ConteoCelda;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RiesgoRepository extends JpaRepository<Riesgo, Long> {

	List<Riesgo> findByFaseIdOrderByCreadoEnDesc(Long faseId);

	@Query(
			"""
			SELECT new bo.edu.ucb.saducb.modules.riesgo.dto.ConteoCelda(r.impacto, r.probabilidad, COUNT(r))
			FROM Riesgo r
			WHERE r.faseId = :faseId AND r.impacto IS NOT NULL AND r.probabilidad IS NOT NULL
				AND (:cicloId IS NULL OR r.cicloId = :cicloId)
			GROUP BY r.impacto, r.probabilidad
			""")
	List<ConteoCelda> contarPorCelda(@Param("faseId") Long faseId, @Param("cicloId") Long cicloId);
}
