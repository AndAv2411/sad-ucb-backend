package bo.edu.ucb.saducb.modules.sistema.repository;

import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Los filtros opcionales van por {@link JpaSpecificationExecutor}, como en {@code AuditoriaLogRepository}. */
public interface RegistroSistemaRepository
		extends JpaRepository<RegistroSistema, Long>, JpaSpecificationExecutor<RegistroSistema> {

	/** Cuántos hubo desde un momento, por origen: [origen, cantidad]. */
	@Query("SELECT r.origen, COUNT(r) FROM RegistroSistema r WHERE r.creadoEn >= :desde GROUP BY r.origen")
	List<Object[]> contarPorOrigenDesde(OffsetDateTime desde);

	@Modifying
	@Query("DELETE FROM RegistroSistema r WHERE r.creadoEn < :limite")
	int borrarAnterioresA(OffsetDateTime limite);
}
