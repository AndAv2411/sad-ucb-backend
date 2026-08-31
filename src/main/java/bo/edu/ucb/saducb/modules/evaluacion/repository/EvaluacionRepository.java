package bo.edu.ucb.saducb.modules.evaluacion.repository;

import bo.edu.ucb.saducb.modules.evaluacion.entity.Evaluacion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluacionRepository extends JpaRepository<Evaluacion, Long> {

	List<Evaluacion> findByProyectoIdOrderByCreadoEnDesc(Long proyectoId);

	Optional<Evaluacion> findByProyectoIdAndUsuarioId(Long proyectoId, Long usuarioId);
}
