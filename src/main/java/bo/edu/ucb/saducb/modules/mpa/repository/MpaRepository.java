package bo.edu.ucb.saducb.modules.mpa.repository;

import bo.edu.ucb.saducb.modules.mpa.entity.Mpa;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MpaRepository extends JpaRepository<Mpa, Long> {

	Optional<Mpa> findByFaseId(Long faseId);
}
