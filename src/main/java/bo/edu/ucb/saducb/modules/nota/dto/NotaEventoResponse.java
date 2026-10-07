package bo.edu.ucb.saducb.modules.nota.dto;

import bo.edu.ucb.saducb.modules.nota.entity.NotaEvento;
import java.time.OffsetDateTime;
import java.util.function.Function;

/** Una vuelta de una tarea, con los nombres ya resueltos (V51). */
public record NotaEventoResponse(
		NotaEvento.Tipo tipo, String motivo, String deNombre, String aNombre, String actorNombre, OffsetDateTime creadoEn) {

	public static NotaEventoResponse desde(NotaEvento e, Function<Long, String> nombreDe) {
		return new NotaEventoResponse(
				e.getTipo(),
				e.getMotivo(),
				nombreDe.apply(e.getDeId()),
				nombreDe.apply(e.getAId()),
				nombreDe.apply(e.getActorId()),
				e.getCreadoEn());
	}
}
