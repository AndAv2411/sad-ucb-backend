package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecursoEntregable;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TiempoRecursoEntregableRepository extends JpaRepository<TiempoRecursoEntregable, Long> {

	List<TiempoRecursoEntregable> findByTiempoRecursoId(Long tiempoRecursoId);

	void deleteByTiempoRecursoId(Long tiempoRecursoId);
}
