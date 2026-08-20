package bo.edu.ucb.saducb.modules.proyecto.repository;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProyectoMiembroRepository extends JpaRepository<ProyectoMiembro, Long> {

	List<ProyectoMiembro> findByProyectoId(Long proyectoId);

	Optional<ProyectoMiembro> findByProyectoIdAndUsuarioId(Long proyectoId, Long usuarioId);

	boolean existsByProyectoIdAndUsuarioId(Long proyectoId, Long usuarioId);
}
