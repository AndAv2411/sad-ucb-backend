package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestreoRepository extends JpaRepository<Muestreo, Long> {

	/** Los muestreos de la sub-fase, en el orden en que se crearon (V39: puede haber varios). */
	List<Muestreo> findByFaseIdOrderByCreadoEnAscIdAsc(Long faseId);
}
