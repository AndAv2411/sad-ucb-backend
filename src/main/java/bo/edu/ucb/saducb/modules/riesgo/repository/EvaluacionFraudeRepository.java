package bo.edu.ucb.saducb.modules.riesgo.repository;

import bo.edu.ucb.saducb.modules.riesgo.entity.EvaluacionFraude;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluacionFraudeRepository extends JpaRepository<EvaluacionFraude, Long> {

	Optional<EvaluacionFraude> findByFaseId(Long faseId);
}
