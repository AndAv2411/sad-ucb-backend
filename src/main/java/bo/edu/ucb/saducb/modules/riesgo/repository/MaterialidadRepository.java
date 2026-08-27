package bo.edu.ucb.saducb.modules.riesgo.repository;

import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialidadRepository extends JpaRepository<Materialidad, Long> {

	Optional<Materialidad> findByFaseId(Long faseId);
}
