package bo.edu.ucb.saducb.modules.actividad.repository;

import bo.edu.ucb.saducb.modules.actividad.entity.ActividadProyecto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ActividadProyectoRepository
		extends JpaRepository<ActividadProyecto, Long>, JpaSpecificationExecutor<ActividadProyecto> {
}
