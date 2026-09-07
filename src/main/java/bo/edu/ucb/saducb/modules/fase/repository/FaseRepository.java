package bo.edu.ucb.saducb.modules.fase.repository;

import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FaseRepository extends JpaRepository<Fase, Long> {

	List<Fase> findByProyectoIdOrderByOrden(Long proyectoId);

	boolean existsByProyectoIdAndEstado(Long proyectoId, EstadoFase estado);
}
