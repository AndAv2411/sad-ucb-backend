package bo.edu.ucb.saducb.modules.cuestionario.repository;

import bo.edu.ucb.saducb.modules.cuestionario.entity.BancoPregunta;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BancoPreguntaRepository extends JpaRepository<BancoPregunta, Long> {

	/** Por categoría y, dentro de cada una, en el orden en que se cargaron (el del documento, para las sembradas). */
	List<BancoPregunta> findAllByOrderByCategoriaAscIdAsc();
}
