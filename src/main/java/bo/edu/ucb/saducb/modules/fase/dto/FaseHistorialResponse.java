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
		/** Quién hizo el paso, para leerlo en el historial sin buscarlo (V37). */
		String usuarioNombre,
		OffsetDateTime creadoEn) {

	public static FaseHistorialResponse desde(FaseHistorial historial, String usuarioNombre) {
		return new FaseHistorialResponse(
				historial.getId(),
				historial.getEstadoAnterior(),
				historial.getEstadoNuevo(),
				historial.getComentario(),
				historial.isRetirada(),
				historial.getUsuarioId(),
				usuarioNombre,
				historial.getCreadoEn());
	}
}
