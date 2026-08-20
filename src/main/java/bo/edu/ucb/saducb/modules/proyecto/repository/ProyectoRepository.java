package bo.edu.ucb.saducb.modules.proyecto.repository;

import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProyectoRepository extends JpaRepository<Proyecto, Long> {

	@Query("SELECT p FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId)")
	Page<Proyecto> findByMiembroUsuarioId(@Param("usuarioId") Long usuarioId, Pageable pageable);

	@Query("SELECT p FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "ORDER BY p.actualizadoEn DESC")
	List<Proyecto> findRecientesPorMiembro(@Param("usuarioId") Long usuarioId, Pageable pageable);

	@Query("SELECT p.estado AS estado, COUNT(p) AS total FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "GROUP BY p.estado")
	List<ConteoPorEstado> contarPorEstadoDeMiembro(@Param("usuarioId") Long usuarioId);

	interface ConteoPorEstado {
		EstadoProyecto getEstado();

		long getTotal();
	}
}
