package bo.edu.ucb.saducb.modules.conocimiento.repository;

import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntornoExternoRepository extends JpaRepository<EntornoExterno, Long> {

	Optional<EntornoExterno> findByFaseId(Long faseId);
}
