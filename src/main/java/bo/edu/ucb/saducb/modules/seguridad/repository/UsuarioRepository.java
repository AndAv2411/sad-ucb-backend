package bo.edu.ucb.saducb.modules.seguridad.repository;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

	Optional<Usuario> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByRolSistema(RolSistema rolSistema);

	// LOWER resuelve mayúsculas, no acentos ("Perez" no matchea "Pérez") — decisión asumida,
	// ver NEXT_STEPS.md. patron ya llega armado ("%texto%", en minúsculas) o null desde
	// UsuarioService — no se arma acá con CONCAT/LOWER sobre el parámetro porque, cuando patron es
	// null, esa combinación dispara "function lower(bytea) does not exist" en Postgres (Hibernate no
	// logra inferir el tipo del parámetro nulo dentro de la función; con el patrón ya armado en Java,
	// LOWER solo envuelve columnas reales, nunca el parámetro).
	@Query("SELECT u FROM Usuario u WHERE "
			+ "(:patron IS NULL OR LOWER(u.nombre) LIKE :patron OR LOWER(u.email) LIKE :patron) "
			+ "AND (:activo IS NULL OR u.activo = :activo)")
	Page<Usuario> buscar(String patron, Boolean activo, Pageable pageable);
}
