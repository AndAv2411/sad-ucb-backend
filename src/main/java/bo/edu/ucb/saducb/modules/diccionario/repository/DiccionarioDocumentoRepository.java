package bo.edu.ucb.saducb.modules.diccionario.repository;

import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DiccionarioDocumentoRepository extends JpaRepository<DiccionarioDocumento, Long> {

	List<DiccionarioDocumento> findByCategoriaOrderBySubidoEnDesc(CategoriaDiccionario categoria);

	List<DiccionarioDocumento> findAllByOrderBySubidoEnDesc();
}
