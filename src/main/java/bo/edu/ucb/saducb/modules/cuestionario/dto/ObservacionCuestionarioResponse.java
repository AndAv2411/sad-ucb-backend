package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioObservacion;
import java.time.OffsetDateTime;
import java.util.function.Function;

/** Las observaciones de un grupo (V62). Sin observaciones (se borraron), {@code texto} y {@code version} van en null. */
public record ObservacionCuestionarioResponse(
		Long cicloId,
		Long seccionId,
		String texto,
		Long actualizadoPor,
		String actualizadoPorNombre,
		OffsetDateTime version) {

	public static ObservacionCuestionarioResponse desde(CuestionarioObservacion o, Function<Long, String> nombreDe) {
		return new ObservacionCuestionarioResponse(
				o.getCicloId(), o.getSeccionId(), o.getTexto(), o.getActualizadoPor(),
				nombreDe.apply(o.getActualizadoPor()), o.getActualizadoEn());
	}

	public static ObservacionCuestionarioResponse vacia(Long cicloId, Long seccionId) {
		return new ObservacionCuestionarioResponse(cicloId, seccionId, null, null, null, null);
	}
}
