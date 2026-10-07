package bo.edu.ucb.saducb.modules.nota.dto;

import bo.edu.ucb.saducb.modules.nota.entity.NotaSubfase;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.function.Function;

/**
 * Una nota de una sub-fase, con los nombres ya resueltos.
 *
 * <p>{@code escritaPorMi} y {@code paraMi} son respecto de quien pide: deciden qué puede hacer la pantalla (quien la
 * escribió la edita o la borra; quien la recibe la marca como lista). Una nota para uno mismo tiene los dos en
 * {@code true}.
 *
 * <p>{@code proyectoId}, {@code proyectoNombre}, {@code faseCodigo} y {@code faseNombre} solo vienen en «Mis tareas»
 * ({@code GET /notas/mias}), que junta notas de varias sub-fases; en la lista de una sub-fase van en {@code null}.
 */
public record NotaResponse(
		Long id,
		Long faseId,
		Long autorId,
		String autorNombre,
		Long destinatarioId,
		String destinatarioNombre,
		String texto,
		LocalDate fechaLimite,
		boolean lista,
		OffsetDateTime listaEn,
		OffsetDateTime creadaEn,
		OffsetDateTime version,
		boolean escritaPorMi,
		boolean paraMi,
		Long proyectoId,
		String proyectoNombre,
		String faseCodigo,
		String faseNombre) {

	public static NotaResponse desde(NotaSubfase n, Function<Long, String> nombreDe, Long yo) {
		return desde(n, nombreDe, yo, null, null, null, null);
	}

	public static NotaResponse desde(
			NotaSubfase n,
			Function<Long, String> nombreDe,
			Long yo,
			Long proyectoId,
			String proyectoNombre,
			String faseCodigo,
			String faseNombre) {
		return new NotaResponse(
				n.getId(),
				n.getFaseId(),
				n.getAutorId(),
				nombreDe.apply(n.getAutorId()),
				n.getDestinatarioId(),
				nombreDe.apply(n.getDestinatarioId()),
				n.getTexto(),
				n.getFechaLimite(),
				n.getListaEn() != null,
				n.getListaEn(),
				n.getCreadaEn(),
				n.getActualizadoEn(),
				n.getAutorId().equals(yo),
				n.getDestinatarioId().equals(yo),
				proyectoId,
				proyectoNombre,
				faseCodigo,
				faseNombre);
	}
}
