package bo.edu.ucb.saducb.modules.evidencia.dto;

import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import java.time.OffsetDateTime;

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
		OffsetDateTime subidoEn) {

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
