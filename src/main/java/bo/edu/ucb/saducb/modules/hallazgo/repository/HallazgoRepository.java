package bo.edu.ucb.saducb.modules.hallazgo.repository;

import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HallazgoRepository extends JpaRepository<Hallazgo, Long> {

	List<Hallazgo> findByProyectoIdOrderByCreadoEnDesc(Long proyectoId);

	/** Para la IA (V64): sin los rechazados, que no son hallazgos; el filtro va en la consulta, antes del tope. */
	List<Hallazgo> findByProyectoIdAndEstadoNotOrderByCreadoEnDesc(Long proyectoId, EstadoHallazgo estado);
}
