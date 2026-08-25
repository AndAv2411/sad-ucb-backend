package bo.edu.ucb.saducb.modules.conocimiento.repository;

import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExternoCompetidor;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntornoExternoCompetidorRepository extends JpaRepository<EntornoExternoCompetidor, Long> {

	List<EntornoExternoCompetidor> findByEntornoExternoIdOrderByOrden(Long entornoExternoId);

	void deleteByEntornoExternoId(Long entornoExternoId);
}
