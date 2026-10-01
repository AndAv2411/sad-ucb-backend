package bo.edu.ucb.saducb.modules.evidencia.repository;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvidenciaRepository extends JpaRepository<Evidencia, Long> {

	/** Solo las vigentes: una evidencia con borrado lógico (V28) desaparece de acá, igual que antes desaparecía
	 * del borrado físico. La usan tanto el listado del proyecto como los anexos del borrador del MPA. */
	@Query("SELECT e FROM Evidencia e WHERE e.proyectoId = :proyectoId "
			+ "AND (:contexto IS NULL OR e.contexto = :contexto) "
			+ "AND (:cicloId IS NULL OR e.cicloId = :cicloId) "
			+ "AND (:faseId IS NULL OR e.faseId = :faseId) "
			+ "AND e.eliminadoEn IS NULL AND e.reemplazadaEn IS NULL "
			+ "ORDER BY e.subidoEn DESC")
	List<Evidencia> buscar(Long proyectoId, ContextoEvidencia contexto, Long cicloId, Long faseId);

	/** Descargar o borrar una evidencia ya borrada lógicamente da 404, igual que una que nunca existió: ver
	 * {@code EvidenciaService.obtenerEvidencia}. */
	Optional<Evidencia> findByIdAndEliminadoEnIsNull(Long id);

	/** La sucesora vigente de una versión, si la hay (V38). */
	Optional<Evidencia> findByAnteriorIdAndEliminadoEnIsNull(Long anteriorId);
}
