package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import java.time.OffsetDateTime;
import java.util.function.Function;

/** Una pregunta de la 3.1 con los nombres de quien la escribió y quien la revisó. {@code version} va en el próximo PUT. */
public record PreguntaCuestionarioResponse(
		Long id,
		Long faseId,
		Long cicloId,
		String cicloNombre,
		/** Su sección (V61), o null. */
		Long seccionId,
		/** Su posición en el ciclo (V61): el número que se ve sale del orden, no se guarda. */
		int orden,
		String texto,
		/** La del banco de la que se copió (V57), o null. */
		Long bancoPreguntaId,
		/** Agregada desde una sugerencia de la IA (V74), con su justificación y su fuente. */
		boolean sugeridoPorIa,
		boolean sinRespaldoNormativo,
		String justificacionAceptacion,
		String fuente,
		EstadoPregunta estado,
		String motivoRechazo,
		Long revisadoPor,
		String revisadoPorNombre,
		OffsetDateTime revisadoEn,
		Long creadoPor,
		String creadoPorNombre,
		OffsetDateTime creadoEn,
		OffsetDateTime version) {

	public static PreguntaCuestionarioResponse desde(PreguntaCuestionario p, Function<Long, String> nombreDe) {
		return new PreguntaCuestionarioResponse(
				p.getId(),
				p.getFaseId(),
				p.getCicloId(),
				p.getCicloNombre(),
				p.getSeccionId(),
				p.getOrden(),
				p.getTexto(),
				p.getBancoPreguntaId(),
				p.isSugeridoPorIa(),
				p.isSinRespaldoNormativo(),
				p.getJustificacionAceptacion(),
				p.getFuente(),
				p.getEstado(),
				p.getMotivoRechazo(),
				p.getRevisadoPor(),
				p.getRevisadoPor() == null ? null : nombreDe.apply(p.getRevisadoPor()),
				p.getRevisadoEn(),
				p.getCreadoPor(),
				nombreDe.apply(p.getCreadoPor()),
				p.getCreadoEn(),
				p.getActualizadoEn());
	}
}
