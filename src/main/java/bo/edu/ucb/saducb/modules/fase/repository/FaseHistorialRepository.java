package bo.edu.ucb.saducb.modules.fase.repository;

import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FaseHistorialRepository extends JpaRepository<FaseHistorial, Long> {

	List<FaseHistorial> findByFaseIdOrderByCreadoEnDesc(Long faseId);
}
