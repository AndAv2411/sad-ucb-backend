package bo.edu.ucb.saducb.modules.alcance.repository;

import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecursoEntregable;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TiempoRecursoEntregableRepository extends JpaRepository<TiempoRecursoEntregable, Long> {

	List<TiempoRecursoEntregable> findByTiempoRecursoId(Long tiempoRecursoId);

	/**
	 * Un {@code DELETE} directo, que se ejecuta en el acto, y no el borrado derivado de Spring Data (2026-10-04). El
	 * derivado carga las filas y las borra al hacer flush, y Hibernate ejecuta las inserciones **antes** que los
	 * borrados: al reemplazar la lista con los mismos entregables, la fila nueva chocaba con la vieja en
	 * UNIQUE(tiempo_recurso_id, tipo_entregable) y el guardado respondía 500.
	 */
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM TiempoRecursoEntregable e WHERE e.tiempoRecursoId = :tiempoRecursoId")
	void deleteByTiempoRecursoId(@Param("tiempoRecursoId") Long tiempoRecursoId);
}
