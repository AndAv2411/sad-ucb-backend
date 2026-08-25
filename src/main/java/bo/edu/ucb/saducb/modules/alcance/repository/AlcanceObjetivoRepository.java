package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlcanceObjetivoRepository extends JpaRepository<AlcanceObjetivo, Long> {

	Optional<AlcanceObjetivo> findByFaseId(Long faseId);
}
