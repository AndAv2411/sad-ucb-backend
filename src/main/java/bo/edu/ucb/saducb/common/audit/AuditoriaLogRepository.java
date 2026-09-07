package bo.edu.ucb.saducb.common.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditoriaLogRepository extends JpaRepository<AuditoriaLog, Long> {

	List<AuditoriaLog> findByAccion(String accion);
}
