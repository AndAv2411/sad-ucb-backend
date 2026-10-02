package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PoblacionElementoRepository extends JpaRepository<PoblacionElemento, Long> {

	/** En el orden del número de registro (la posición de importación, V39): el mismo que usa el sorteo. */
	Page<PoblacionElemento> findByMuestreoIdOrderByPosicion(Long muestreoId, Pageable pageable);

	List<PoblacionElemento> findByMuestreoIdOrderByPosicion(Long muestreoId);

	/**
	 * Un solo DELETE. El derivado ({@code deleteBy...}) cargaba cada registro y lo borraba por separado: con una población
	 * de 50.000, reimportarla empezaba por 50.000 DELETE.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("DELETE FROM PoblacionElemento p WHERE p.muestreoId = :muestreoId")
	void deleteByMuestreoId(@Param("muestreoId") Long muestreoId);

	/** Los registros de esas posiciones: para mostrar junto a la muestra la fila completa de cada uno (V42). */
	List<PoblacionElemento> findByMuestreoIdAndPosicionIn(Long muestreoId, Collection<Integer> posiciones);

	long countByMuestreoId(Long muestreoId);

	long countByMuestreoIdAndSeleccionadoTrue(Long muestreoId);
}
