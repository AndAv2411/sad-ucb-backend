package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EquipoEncargoRepository extends JpaRepository<EquipoEncargo, Long> {

	List<EquipoEncargo> findByAlcanceObjetivoIdOrderByOrden(Long alcanceObjetivoId);

	void deleteByAlcanceObjetivoId(Long alcanceObjetivoId);
}
