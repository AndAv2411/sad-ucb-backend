package bo.edu.ucb.saducb.modules.ciclo.repository;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CicloAuditoriaRepository extends JpaRepository<CicloAuditoria, Long> {

	List<CicloAuditoria> findByProyectoIdOrderByNombreAsc(Long proyectoId);

	boolean existsByProyectoIdAndNombre(Long proyectoId, String nombre);
}
