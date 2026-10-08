package bo.edu.ucb.saducb.modules.diccionario.repository;

import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface DiccionarioDocumentoRepository extends JpaRepository<DiccionarioDocumento, Long> {

	List<DiccionarioDocumento> findByCategoriaOrderBySubidoEnDesc(CategoriaDiccionario categoria);

	List<DiccionarioDocumento> findAllByOrderBySubidoEnDesc();

	/** Si la IA tiene al menos un documento en su base de conocimientos. */
	boolean existsByEstadoIa(EstadoIndexacionIa estadoIa);

	/**
	 * Cambia solo el estado de IA, sin cargar ni reescribir el resto del documento. Lo usa DiccionarioIaService,
	 * que no sostiene una transacción mientras espera al servicio de IA: cada cambio se confirma apenas ocurre.
	 * Si el documento se eliminó en el medio, no actualiza nada, cuando un save lo volvería a crear.
	 */
	@Modifying
	@Transactional
	@Query("UPDATE DiccionarioDocumento d SET d.estadoIa = :estado, d.fragmentosIa = :fragmentos WHERE d.id = :id")
	int actualizarEstadoIa(
			@Param("id") Long id, @Param("estado") EstadoIndexacionIa estado, @Param("fragmentos") Integer fragmentos);

	/**
	 * Al arrancar (2026-10-08): una incorporación que quedó a medias porque el backend se detuvo pasa a ERROR. Conserva
	 * el conteo de la indexación anterior, que es lo que la IA sigue usando (el reemplazo de fragmentos es atómico).
	 */
	@Modifying
	@Transactional
	@Query("UPDATE DiccionarioDocumento d SET d.estadoIa = bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa.ERROR "
			+ "WHERE d.estadoIa = bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa.INDEXANDO")
	int marcarIndexacionesInterrumpidas();
}
