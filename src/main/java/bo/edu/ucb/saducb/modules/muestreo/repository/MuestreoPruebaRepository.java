package bo.edu.ucb.saducb.modules.muestreo.repository;

import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoPrueba;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MuestreoPruebaRepository extends JpaRepository<MuestreoPrueba, Long> {

	/**
	 * Un `DELETE` directo (ver `TiempoRecursoEntregableRepository`): se ejecuta en el acto, no al hacer flush. Sin
	 * `clearAutomatically`: quien lo llama sigue trabajando con el muestreo, que tiene que seguir en el contexto.
	 */
	@Modifying(flushAutomatically = true)
	@Query("DELETE FROM MuestreoPrueba p WHERE p.muestreoId = :muestreoId")
	void borrar(@Param("muestreoId") Long muestreoId);
}
