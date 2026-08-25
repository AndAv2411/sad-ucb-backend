package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecursoSucursal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TiempoRecursoSucursalRepository extends JpaRepository<TiempoRecursoSucursal, Long> {

	List<TiempoRecursoSucursal> findByTiempoRecursoIdOrderByOrden(Long tiempoRecursoId);

	void deleteByTiempoRecursoId(Long tiempoRecursoId);
}
