package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.common.audit.TieneProyectoId;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import java.time.OffsetDateTime;
import java.util.function.Function;

/**
 * Una sub-fase con sus tres firmas (V37): quién la elaboró, quién la revisó y quién la aprobó, con nombre y fecha, y
 * quién la observó por última vez. Los nombres van resueltos para que la pantalla muestre "Elaborado por Ana Pérez"
 * sin buscar a nadie.
 */
public record FaseResponse(
		Long id,
		Long proyectoId,
		short fasePadre,
		String codigo,
		String nombre,
		short orden,
		EstadoFase estado,
		Long preparadoPor,
		String preparadoPorNombre,
		OffsetDateTime preparadoEn,
		Long revisadoPor,
		String revisadoPorNombre,
		OffsetDateTime revisadoEn,
		Long aprobadoPor,
		String aprobadoPorNombre,
		OffsetDateTime aprobadoEn,
		Long observadoPor,
		String observadoPorNombre,
		OffsetDateTime observadoEn,
		String comentarioObservacion)
		implements TieneProyectoId {

	/** @param nombres el nombre de un usuario por su id (null si no se conoce) */
	public static FaseResponse desde(Fase fase, Function<Long, String> nombres) {
		Function<Long, String> nombre = id -> id == null ? null : nombres.apply(id);
		return new FaseResponse(
				fase.getId(),
				fase.getProyectoId(),
				fase.getFasePadre(),
				fase.getCodigo(),
				fase.getNombre(),
				fase.getOrden(),
				fase.getEstado(),
				fase.getPreparadoPor(),
				nombre.apply(fase.getPreparadoPor()),
				fase.getPreparadoEn(),
				fase.getRevisadoPor(),
				nombre.apply(fase.getRevisadoPor()),
				fase.getRevisadoEn(),
				fase.getAprobadoPor(),
				nombre.apply(fase.getAprobadoPor()),
				fase.getAprobadoEn(),
				fase.getObservadoPor(),
				nombre.apply(fase.getObservadoPor()),
				fase.getObservadoEn(),
				fase.getComentarioObservacion());
	}

	@Override
	public Long getProyectoId() {
		return proyectoId();
	}
}
