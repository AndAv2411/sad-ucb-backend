package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.ManejoRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import java.time.OffsetDateTime;

public record RiesgoResponse(
		Long id,
		Long faseId,
		String descripcion,
		String categoria,
		ManejoRiesgo manejoRiesgo,
		Short impacto,
		Short probabilidad,
		Short puntuacion,
		String estrategiaControl,
		String comentarios,
		boolean sugeridoPorIa,
		String referenciaNia,
		OffsetDateTime creadoEn,
		/** Para el bloqueo optimista al editar: se devuelve tal cual en el PUT. */
		OffsetDateTime version) {

	public static RiesgoResponse desde(Riesgo r) {
		return new RiesgoResponse(
				r.getId(),
				r.getFaseId(),
				r.getDescripcion(),
				r.getCategoria(),
				r.getManejoRiesgo(),
				r.getImpacto(),
				r.getProbabilidad(),
				r.getPuntuacion(),
				r.getEstrategiaControl(),
				r.getComentarios(),
				r.isSugeridoPorIa(),
				r.getReferenciaNia(),
				r.getCreadoEn(),
				r.getActualizadoEn());
	}
}
