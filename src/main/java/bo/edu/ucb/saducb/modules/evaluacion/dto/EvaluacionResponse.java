package bo.edu.ucb.saducb.modules.evaluacion.dto;

import bo.edu.ucb.saducb.modules.evaluacion.entity.Evaluacion;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record EvaluacionResponse(
		Long id,
		Long proyectoId,
		Long usuarioId,
		Long evaluadoPor,
		BigDecimal nota,
		String comentario,
		OffsetDateTime creadoEn) {

	public static EvaluacionResponse desde(Evaluacion e) {
		return new EvaluacionResponse(
				e.getId(), e.getProyectoId(), e.getUsuarioId(), e.getEvaluadoPor(), e.getNota(), e.getComentario(), e.getCreadoEn());
	}
}
