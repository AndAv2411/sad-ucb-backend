package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestreoRepository extends JpaRepository<Muestreo, Long> {

	Optional<Muestreo> findByFaseId(Long faseId);
}
