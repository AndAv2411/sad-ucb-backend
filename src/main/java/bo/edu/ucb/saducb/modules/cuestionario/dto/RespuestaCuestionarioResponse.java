package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.RespuestaCuestionario;
import java.time.OffsetDateTime;
import java.util.function.Function;

/** La respuesta a una pregunta, con quién la dio y cuándo (V62). Sin respuesta (se borró), {@code respuesta} es null. */
public record RespuestaCuestionarioResponse(
		Long preguntaId,
		RespuestaCuestionario respuesta,
		Long respondidoPor,
		String respondidoPorNombre,
		OffsetDateTime respondidoEn) {

	public static RespuestaCuestionarioResponse desde(CuestionarioRespuesta r, Function<Long, String> nombreDe) {
		return new RespuestaCuestionarioResponse(
				r.getPreguntaId(), r.getRespuesta(), r.getRespondidoPor(), nombreDe.apply(r.getRespondidoPor()),
				r.getRespondidoEn());
	}

	public static RespuestaCuestionarioResponse vacia(Long preguntaId) {
		return new RespuestaCuestionarioResponse(preguntaId, null, null, null, null);
	}
}
