package bo.edu.ucb.saducb.modules.hallazgo.dto;

import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.ImpactoHallazgo;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * Con la revisión (V64, P5): {@code estado}, el motivo si se rechazó, quién y cuándo; {@code version} para editar. Con
 * sus archivos (V65, P6), en la versión vigente. Con el impacto y la marca de debilidad de control interno (V67).
 */
public record HallazgoResponse(
		Long id,
		Long proyectoId,
		String condicion,
		String criterio,
		String causa,
		String efecto,
		String recomendacion,
		ImpactoHallazgo impacto,
		boolean debilidadControlInterno,
		EstadoHallazgo estado,
		String motivoRechazo,
		Long revisadoPor,
		String revisadoPorNombre,
		OffsetDateTime revisadoEn,
		Long creadoPor,
		OffsetDateTime creadoEn,
		OffsetDateTime version,
		List<ArchivoHallazgoResponse> archivos) {

	public static HallazgoResponse desde(Hallazgo h, Function<Long, String> nombre, List<ArchivoHallazgoResponse> archivos) {
		return new HallazgoResponse(
				h.getId(),
				h.getProyectoId(),
				h.getCondicion(),
				h.getCriterio(),
				h.getCausa(),
				h.getEfecto(),
				h.getRecomendacion(),
				h.getImpacto(),
				h.isDebilidadControlInterno(),
				h.getEstado(),
				h.getMotivoRechazo(),
				h.getRevisadoPor(),
				h.getRevisadoPor() == null ? null : nombre.apply(h.getRevisadoPor()),
				h.getRevisadoEn(),
				h.getCreadoPor(),
				h.getCreadoEn(),
				h.getActualizadoEn(),
				archivos);
	}
}
