package bo.edu.ucb.saducb.modules.evidencia.dto;

import bo.edu.ucb.saducb.common.audit.TieneProyectoId;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import java.time.OffsetDateTime;

/** {@code implements TieneProyectoId}: así {@code AuditoriaLogAspect} puede registrar en qué proyecto pasó una
 * acción auditada que devuelve este DTO (hoy, borrar una evidencia — ver {@code EvidenciaService.eliminar}). */
public record EvidenciaResponse(
		Long id,
		Long proyectoId,
		Long faseId,
		Long cicloId,
		ContextoEvidencia contexto,
		String nombreArchivo,
		String descripcion,
		String tipoMime,
		Long tamanoBytes,
		Long subidoPor,
		OffsetDateTime subidoEn)
		implements TieneProyectoId {

	@Override
	public Long getProyectoId() {
		return proyectoId();
	}

	public static EvidenciaResponse desde(Evidencia evidencia) {
		return new EvidenciaResponse(
				evidencia.getId(),
				evidencia.getProyectoId(),
				evidencia.getFaseId(),
				evidencia.getCicloId(),
				evidencia.getContexto(),
				evidencia.getNombreArchivo(),
				evidencia.getDescripcion(),
				evidencia.getTipoMime(),
				evidencia.getTamanoBytes(),
				evidencia.getSubidoPor(),
				evidencia.getSubidoEn());
	}
}
