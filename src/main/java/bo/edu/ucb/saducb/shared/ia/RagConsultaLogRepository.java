package bo.edu.ucb.saducb.shared.ia;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RagConsultaLogRepository extends JpaRepository<RagConsultaLog, Long> {

	List<RagConsultaLog> findByProyectoIdOrderByIdDesc(Long proyectoId);

	/** Las consultas que la IA respondió para un proyecto: lo que cuenta {@link LimiteConsultasIa}. */
	long countByProyectoId(Long proyectoId);

	/** Para «Estado del sistema» (V66): cuántas consultas respondió la IA desde un momento. */
	long countByCreadoEnGreaterThanEqual(java.time.OffsetDateTime desde);
}
