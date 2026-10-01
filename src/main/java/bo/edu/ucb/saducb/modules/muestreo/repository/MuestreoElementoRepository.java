package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestreoElementoRepository extends JpaRepository<MuestreoElemento, Long> {

	/** Las partidas específicas primero (el orden descendente del tipo las pone antes) y cada grupo por registro. */
	List<MuestreoElemento> findByMuestreoIdOrderByTipoDescPosicionAscIdAsc(Long muestreoId);

	long countByMuestreoIdAndTipo(Long muestreoId, TipoMuestreoElemento tipo);

	void deleteByMuestreoId(Long muestreoId);
}
