package bo.edu.ucb.saducb.modules.evidencia.repository;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvidenciaRepository extends JpaRepository<Evidencia, Long> {

	@Query("SELECT e FROM Evidencia e WHERE e.proyectoId = :proyectoId "
			+ "AND (:contexto IS NULL OR e.contexto = :contexto) "
			+ "AND (:cicloId IS NULL OR e.cicloId = :cicloId) "
			+ "AND (:faseId IS NULL OR e.faseId = :faseId) "
			+ "ORDER BY e.subidoEn DESC")
	List<Evidencia> buscar(Long proyectoId, ContextoEvidencia contexto, Long cicloId, Long faseId);
}
