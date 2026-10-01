package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.ManejoRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import java.time.OffsetDateTime;

public record RiesgoResponse(
		Long id,
		Long faseId,
		String descripcion,
		Long cicloId,
		String cicloNombre,
		ManejoRiesgo manejoRiesgo,
		Short impacto,
		Short probabilidad,
		Short puntuacion,
		/** Derivado de la puntuación, como el mapa de calor: se muestra, nunca se envía. */
		NivelRiesgo riesgoInherente,
		NivelRiesgo riesgoControl,
		/** Derivado de inherente x control (ver {@code ModeloRiesgoAuditoria}): también de solo lectura. */
		NivelRiesgo riesgoIncorreccionMaterial,
		/** El que decidió el auditor, que puede apartarse de la sugerencia del sistema. */
		NivelRiesgo riesgoDeteccion,
		String estrategiaControl,
		String comentarios,
		boolean sugeridoPorIa,
		/** Por qué se aceptó la sugerencia de la IA; null en un riesgo cargado a mano. */
		String justificacionAceptacion,
		String referenciaNia,
		OffsetDateTime creadoEn,
		/** Para el bloqueo optimista al editar: se devuelve tal cual en el PUT. */
		OffsetDateTime version) {

	public static RiesgoResponse desde(Riesgo r) {
		NivelRiesgo inherente = ModeloRiesgoAuditoria.inherenteDe(r.getPuntuacion());
		return new RiesgoResponse(
				r.getId(),
				r.getFaseId(),
				r.getDescripcion(),
				r.getCicloId(),
				r.getCicloNombre(),
				r.getManejoRiesgo(),
				r.getImpacto(),
				r.getProbabilidad(),
				r.getPuntuacion(),
				inherente,
				r.getRiesgoControl(),
				ModeloRiesgoAuditoria.incorreccionMaterial(inherente, r.getRiesgoControl()),
				r.getRiesgoDeteccion(),
				r.getEstrategiaControl(),
				r.getComentarios(),
				r.isSugeridoPorIa(),
				r.getJustificacionAceptacion(),
				r.getReferenciaNia(),
				r.getCreadoEn(),
				r.getActualizadoEn());
	}
}
