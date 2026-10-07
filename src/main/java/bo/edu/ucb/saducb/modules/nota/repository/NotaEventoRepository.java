package bo.edu.ucb.saducb.modules.nota.repository;

import bo.edu.ucb.saducb.modules.nota.entity.NotaEvento;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotaEventoRepository extends JpaRepository<NotaEvento, Long> {

	/** El historial de varias notas de una vez, de lo más viejo a lo más nuevo: una consulta por lista, no por nota. */
	List<NotaEvento> findByNotaIdInOrderByCreadoEnAscIdAsc(Collection<Long> notaIds);
}
