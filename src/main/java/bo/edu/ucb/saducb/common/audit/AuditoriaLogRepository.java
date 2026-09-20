package bo.edu.ucb.saducb.common.audit;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

/**
 * La búsqueda con filtros va por {@link JpaSpecificationExecutor} y no por un {@code @Query} con
 * {@code :param IS NULL}, que es el patrón del resto del proyecto. El motivo es concreto: con cinco
 * filtros opcionales, Postgres no puede tipar un parámetro nulo suelto y responde "could not
 * determine data type of parameter" (la misma familia de problema que está anotada en
 * {@code UsuarioRepository.buscar}). Y {@code COALESCE} tampoco sirve acá, porque
 * {@code proyecto_id} y {@code usuario_id} <b>son</b> nulos en muchas filas: comparar una columna
 * nula contra sí misma da NULL y esas filas desaparecerían del listado sin filtro.
 *
 * <p>Con un criterio armado en Java el filtro ausente simplemente no se agrega, que es lo que se
 * quiere decir.
 */
public interface AuditoriaLogRepository
		extends JpaRepository<AuditoriaLog, Long>, JpaSpecificationExecutor<AuditoriaLog> {

	List<AuditoriaLog> findByAccion(String accion);

	@Query("SELECT DISTINCT a.accion FROM AuditoriaLog a ORDER BY a.accion")
	List<String> accionesRegistradas();
}
