package bo.edu.ucb.saducb.modules.flujograma.repository;

import bo.edu.ucb.saducb.modules.flujograma.entity.FlujogramaRevision;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FlujogramaRevisionRepository extends JpaRepository<FlujogramaRevision, Long> {

	List<FlujogramaRevision> findByFaseId(Long faseId);

	Optional<FlujogramaRevision> findByFaseIdAndCicloId(Long faseId, Long cicloId);
}
