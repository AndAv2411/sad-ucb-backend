package bo.edu.ucb.saducb.modules.evidencia.repository;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenciaRepository extends JpaRepository<Evidencia, Long> {

	List<Evidencia> findByProyectoIdOrderBySubidoEnDesc(Long proyectoId);

	List<Evidencia> findByProyectoIdAndContextoOrderBySubidoEnDesc(Long proyectoId, ContextoEvidencia contexto);
}
