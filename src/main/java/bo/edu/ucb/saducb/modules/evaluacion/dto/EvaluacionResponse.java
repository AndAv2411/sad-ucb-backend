package bo.edu.ucb.saducb.modules.evaluacion.dto;

import bo.edu.ucb.saducb.modules.evaluacion.entity.Evaluacion;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** {@code puntajes}: los de la rúbrica (V73); null en una evaluación con la nota directa. */
public record EvaluacionResponse(
		Long id,
		Long proyectoId,
		Long usuarioId,
		Long evaluadoPor,
		BigDecimal nota,
		PuntajesRubrica puntajes,
		String comentario,
		OffsetDateTime creadoEn) {

	public static EvaluacionResponse desde(Evaluacion e) {
		PuntajesRubrica puntajes = e.getPuntajeConocimiento() == null
				? null
				: new PuntajesRubrica(
						e.getPuntajeConocimiento(), e.getPuntajePapeles(), e.getPuntajeEquipo(), e.getPuntajePlazos());
		return new EvaluacionResponse(
				e.getId(), e.getProyectoId(), e.getUsuarioId(), e.getEvaluadoPor(), e.getNota(), puntajes,
				e.getComentario(), e.getCreadoEn());
	}
}
