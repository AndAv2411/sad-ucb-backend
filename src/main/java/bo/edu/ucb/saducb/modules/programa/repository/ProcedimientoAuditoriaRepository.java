package bo.edu.ucb.saducb.modules.programa.repository;

import bo.edu.ucb.saducb.modules.programa.entity.ProcedimientoAuditoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcedimientoAuditoriaRepository extends JpaRepository<ProcedimientoAuditoria, Long> {

	/** En el orden en que se escribieron: un programa se lee de arriba abajo, como se armó. */
	List<ProcedimientoAuditoria> findByFaseIdOrderByCreadoEnAscIdAsc(Long faseId);
}
