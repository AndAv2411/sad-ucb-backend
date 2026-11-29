package bo.edu.ucb.saducb.modules.ciclo.repository;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CicloAuditoriaRepository extends JpaRepository<CicloAuditoria, Long> {

	List<CicloAuditoria> findByProyectoIdOrderByNombreAsc(Long proyectoId);

	boolean existsByProyectoIdAndNombre(Long proyectoId, String nombre);

	/**
	 * Las sub-fases revisadas o aprobadas que usan el ciclo, como «3.2|APROBADO», en el orden del proyecto (revisión del
	 * 2026-11-29, #4). Lo que cuelga de un ciclo: las preguntas, secciones y observaciones de la 3.1 (se borran con él),
	 * la revisión del flujograma y los archivos de la 3.2 (la revisión se borra; los archivos quedan sin ciclo), su
	 * entendimiento (vive en el propio ciclo y es de la 3.2), y los riesgos de la 4.3 y los procedimientos de la 5.3
	 * (quedan sin ciclo). Borrarlo o renombrarlo cambiaría lo que alguien ya revisó.
	 */
	@Query(value = """
			SELECT f.codigo || '|' || f.estado
			FROM fase f
			JOIN ciclo_auditoria c ON c.id = :cicloId AND c.proyecto_id = f.proyecto_id
			WHERE f.estado IN ('REVISADO', 'APROBADO') AND (
			     EXISTS (SELECT 1 FROM cuestionario_pregunta x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM cuestionario_seccion x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM cuestionario_observacion x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM flujograma_revision x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM evidencia x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM riesgo x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR EXISTS (SELECT 1 FROM procedimiento_auditoria x WHERE x.fase_id = f.id AND x.ciclo_id = c.id)
			  OR (f.codigo = '3.2' AND (c.narrativa_proceso IS NOT NULL OR c.prueba_recorrido IS NOT NULL)))
			ORDER BY f.orden""", nativeQuery = true)
	List<String> subfasesCerradasQueLoUsan(@Param("cicloId") Long cicloId);
}
