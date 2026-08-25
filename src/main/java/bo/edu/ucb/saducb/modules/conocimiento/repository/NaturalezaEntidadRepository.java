package bo.edu.ucb.saducb.modules.conocimiento.repository;

import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NaturalezaEntidadRepository extends JpaRepository<NaturalezaEntidad, Long> {

	Optional<NaturalezaEntidad> findByFaseId(Long faseId);
}
