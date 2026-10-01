package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PoblacionElementoRepository extends JpaRepository<PoblacionElemento, Long> {

	/** En el orden del número de registro (la posición de importación, V39): el mismo que usa el sorteo. */
	Page<PoblacionElemento> findByMuestreoIdOrderByPosicion(Long muestreoId, Pageable pageable);

	List<PoblacionElemento> findByMuestreoIdOrderByPosicion(Long muestreoId);

	void deleteByMuestreoId(Long muestreoId);

	long countByMuestreoId(Long muestreoId);

	long countByMuestreoIdAndSeleccionadoTrue(Long muestreoId);
}
