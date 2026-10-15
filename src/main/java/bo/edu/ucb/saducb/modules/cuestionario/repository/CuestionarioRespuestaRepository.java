package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CuestionarioRespuestaRepository extends JpaRepository<CuestionarioRespuesta, Long> {

	List<CuestionarioRespuesta> findByFaseId(Long faseId);
}
