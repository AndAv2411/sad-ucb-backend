package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoSorteo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestreoSorteoRepository extends JpaRepository<MuestreoSorteo, Long> {

	/** El historial de un muestreo, del más reciente al más antiguo. */
	List<MuestreoSorteo> findByMuestreoIdOrderByEjecutadoEnDescIdDesc(Long muestreoId);
}
