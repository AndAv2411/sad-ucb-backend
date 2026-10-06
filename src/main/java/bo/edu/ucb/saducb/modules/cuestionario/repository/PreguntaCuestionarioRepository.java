package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PreguntaCuestionarioRepository extends JpaRepository<PreguntaCuestionario, Long> {

	List<PreguntaCuestionario> findByFaseIdOrderByCreadoEnAscIdAsc(Long faseId);

	List<PreguntaCuestionario> findByFaseIdAndEstadoOrderByCreadoEnAscIdAsc(Long faseId, EstadoPregunta estado);

	long countByCicloId(Long cicloId);
}
