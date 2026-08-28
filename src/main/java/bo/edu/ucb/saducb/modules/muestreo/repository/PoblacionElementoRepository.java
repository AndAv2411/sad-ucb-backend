package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PoblacionElementoRepository extends JpaRepository<PoblacionElemento, Long> {

	Page<PoblacionElemento> findByMuestreoIdOrderByNumeroFila(Long muestreoId, Pageable pageable);

	List<PoblacionElemento> findByMuestreoIdOrderByNumeroFila(Long muestreoId);

	void deleteByMuestreoId(Long muestreoId);

	long countByMuestreoId(Long muestreoId);
}
