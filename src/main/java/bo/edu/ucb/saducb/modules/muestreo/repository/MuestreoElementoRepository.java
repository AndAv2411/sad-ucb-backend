package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MuestreoElementoRepository extends JpaRepository<MuestreoElemento, Long> {

	List<MuestreoElemento> findByMuestreoIdOrderByTipoDescNumeroRegistro(Long muestreoId);

	void deleteByMuestreoId(Long muestreoId);
}
