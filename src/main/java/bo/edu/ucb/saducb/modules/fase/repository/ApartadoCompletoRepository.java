package bo.edu.ucb.saducb.modules.fase.repository;

import bo.edu.ucb.saducb.modules.fase.entity.ApartadoCompleto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApartadoCompletoRepository extends JpaRepository<ApartadoCompleto, Long> {

	List<ApartadoCompleto> findByFaseIdOrderByMarcadoEn(Long faseId);

	Optional<ApartadoCompleto> findByFaseIdAndClave(Long faseId, String clave);

	/**
	 * Marca o vuelve a marcar, en una sola sentencia: dos personas marcando el mismo apartado a la vez no chocan con la
	 * restricción única (la segunda reemplaza a la primera), cosa que un «buscar y después insertar» no garantiza.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(
			value = """
					INSERT INTO apartado_completo (fase_id, clave, huella, marcado_por, marcado_en)
					VALUES (:faseId, :clave, :huella, :usuarioId, now())
					ON CONFLICT (fase_id, clave)
					DO UPDATE SET huella = EXCLUDED.huella, marcado_por = EXCLUDED.marcado_por, marcado_en = now()
					""",
			nativeQuery = true)
	void marcar(
			@Param("faseId") Long faseId,
			@Param("clave") String clave,
			@Param("huella") String huella,
			@Param("usuarioId") Long usuarioId);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("DELETE FROM ApartadoCompleto a WHERE a.faseId = :faseId AND a.clave = :clave")
	int desmarcar(@Param("faseId") Long faseId, @Param("clave") String clave);
}
