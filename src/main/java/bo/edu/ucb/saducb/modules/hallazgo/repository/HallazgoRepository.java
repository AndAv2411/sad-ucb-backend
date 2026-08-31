package bo.edu.ucb.saducb.modules.hallazgo.repository;

import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HallazgoRepository extends JpaRepository<Hallazgo, Long> {

	List<Hallazgo> findByProyectoIdOrderByCreadoEnDesc(Long proyectoId);
}
