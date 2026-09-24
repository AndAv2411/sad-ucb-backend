package bo.edu.ucb.saducb.modules.riesgo.repository;

import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialidadEspecificaRepository extends JpaRepository<MaterialidadEspecifica, Long> {

	List<MaterialidadEspecifica> findByMaterialidadIdOrderByOrden(Long materialidadId);

	void deleteByMaterialidadId(Long materialidadId);
}
