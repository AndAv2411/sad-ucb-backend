package bo.edu.ucb.saducb.modules.asunto.repository;

import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AsuntoClaveRepository extends JpaRepository<AsuntoClave, Long> {

	/** En el orden en que se escribieron, como el programa de la 5.3. */
	List<AsuntoClave> findByFaseIdOrderByCreadoEnAscIdAsc(Long faseId);
}
