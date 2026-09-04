package bo.edu.ucb.saducb.modules.proyecto.repository;

import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProyectoRepository extends JpaRepository<Proyecto, Long> {

	// patron ya armado en Java ("%texto%", minúsculas) o null desde ProyectoService — no se arma acá
	// con CONCAT()/LOWER() sobre el parámetro: esa combinación dispara "function lower(bytea) does not
	// exist" en Postgres cuando el parámetro es null (mismo problema ya resuelto en
	// UsuarioRepository.buscar). Dos consultas separadas a propósito, una por rama de
	// ProyectoService.listar — nunca una sola query con el scoping de membresía condicionado a un
	// parámetro que pueda llegar null: es lo que evita que un usuario normal termine viendo proyectos
	// ajenos si ese condicional se escribe mal.
	@Query("SELECT p FROM Proyecto p WHERE "
			+ "(:patron IS NULL OR LOWER(p.nombre) LIKE :patron OR LOWER(p.razonSocial) LIKE :patron) "
			+ "AND (:estado IS NULL OR p.estado = :estado) "
			+ "AND (:periodo IS NULL OR p.periodo = :periodo)")
	Page<Proyecto> buscar(
			@Param("patron") String patron,
			@Param("estado") EstadoProyecto estado,
			@Param("periodo") String periodo,
			Pageable pageable);

	@Query("SELECT p FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "AND (:patron IS NULL OR LOWER(p.nombre) LIKE :patron OR LOWER(p.razonSocial) LIKE :patron) "
			+ "AND (:estado IS NULL OR p.estado = :estado) "
			+ "AND (:periodo IS NULL OR p.periodo = :periodo)")
	Page<Proyecto> buscarPorMiembro(
			@Param("usuarioId") Long usuarioId,
			@Param("patron") String patron,
			@Param("estado") EstadoProyecto estado,
			@Param("periodo") String periodo,
			Pageable pageable);

	// Para GET /proyectos/periodos: mismo autoscoping que el listado (una consulta por rama, nunca
	// una sola condicionada a un parámetro nullable) — excluye NULL (proyectos sin cohorte asignada)
	// y ordena descendente porque el formato "AAAA-N" ordena bien alfabéticamente sin lógica extra.
	@Query("SELECT DISTINCT p.periodo FROM Proyecto p WHERE p.periodo IS NOT NULL ORDER BY p.periodo DESC")
	List<String> listarPeriodosDistintos();

	@Query("SELECT DISTINCT p.periodo FROM Proyecto p WHERE p.periodo IS NOT NULL AND p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "ORDER BY p.periodo DESC")
	List<String> listarPeriodosDistintosPorMiembro(@Param("usuarioId") Long usuarioId);

	@Query("SELECT p FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "ORDER BY p.actualizadoEn DESC")
	List<Proyecto> findRecientesPorMiembro(@Param("usuarioId") Long usuarioId, Pageable pageable);

	@Query("SELECT p.estado AS estado, COUNT(p) AS total FROM Proyecto p WHERE p.id IN "
			+ "(SELECT pm.proyectoId FROM ProyectoMiembro pm WHERE pm.usuarioId = :usuarioId) "
			+ "GROUP BY p.estado")
	List<ConteoPorEstado> contarPorEstadoDeMiembro(@Param("usuarioId") Long usuarioId);

	interface ConteoPorEstado {
		EstadoProyecto getEstado();

		long getTotal();
	}
}
