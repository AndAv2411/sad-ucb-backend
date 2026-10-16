package bo.edu.ucb.saducb.modules.hallazgo.repository;

import bo.edu.ucb.saducb.modules.hallazgo.entity.HallazgoEvidencia;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HallazgoEvidenciaRepository extends JpaRepository<HallazgoEvidencia, HallazgoEvidencia.Clave> {

	List<HallazgoEvidencia> findByHallazgoIdInOrderByVinculadoEnAsc(Collection<Long> hallazgoIds);

	List<HallazgoEvidencia> findByHallazgoIdOrderByVinculadoEnAsc(Long hallazgoId);
}
