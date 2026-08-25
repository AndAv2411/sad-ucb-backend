package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TiempoRecursoRepository extends JpaRepository<TiempoRecurso, Long> {

	Optional<TiempoRecurso> findByFaseId(Long faseId);
}
