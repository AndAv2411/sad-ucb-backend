package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.common.audit.TieneProyectoId;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import java.time.OffsetDateTime;

public record FaseResponse(
		Long id,
		Long proyectoId,
		short fasePadre,
		String codigo,
		String nombre,
		short orden,
		EstadoFase estado,
		Long preparadoPor,
		OffsetDateTime preparadoEn,
		Long revisadoPor,
		OffsetDateTime revisadoEn,
		String comentarioObservacion)
		implements TieneProyectoId {

	public static FaseResponse desde(Fase fase) {
		return new FaseResponse(
				fase.getId(),
				fase.getProyectoId(),
				fase.getFasePadre(),
				fase.getCodigo(),
				fase.getNombre(),
				fase.getOrden(),
				fase.getEstado(),
				fase.getPreparadoPor(),
				fase.getPreparadoEn(),
				fase.getRevisadoPor(),
				fase.getRevisadoEn(),
				fase.getComentarioObservacion());
	}

	@Override
	public Long getProyectoId() {
		return proyectoId();
	}
}
