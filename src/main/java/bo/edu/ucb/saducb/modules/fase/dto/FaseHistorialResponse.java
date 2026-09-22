package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import java.time.OffsetDateTime;

public record FaseHistorialResponse(
		Long id,
		EstadoFase estadoAnterior,
		EstadoFase estadoNuevo,
		String comentario,
		boolean retirada,
		Long usuarioId,
		OffsetDateTime creadoEn) {

	public static FaseHistorialResponse desde(FaseHistorial historial) {
		return new FaseHistorialResponse(
				historial.getId(),
				historial.getEstadoAnterior(),
				historial.getEstadoNuevo(),
				historial.getComentario(),
				historial.isRetirada(),
				historial.getUsuarioId(),
				historial.getCreadoEn());
	}
}
