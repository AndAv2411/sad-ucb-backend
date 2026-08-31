package bo.edu.ucb.saducb.modules.hallazgo.dto;

import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import java.time.OffsetDateTime;

public record HallazgoResponse(
		Long id,
		Long proyectoId,
		String condicion,
		String criterio,
		String causa,
		String efecto,
		String recomendacion,
		Long creadoPor,
		OffsetDateTime creadoEn) {

	public static HallazgoResponse desde(Hallazgo h) {
		return new HallazgoResponse(
				h.getId(),
				h.getProyectoId(),
				h.getCondicion(),
				h.getCriterio(),
				h.getCausa(),
				h.getEfecto(),
				h.getRecomendacion(),
				h.getCreadoPor(),
				h.getCreadoEn());
	}
}
