package bo.edu.ucb.saducb.modules.programa.dto;

import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import java.time.OffsetDateTime;

/**
 * Un procedimiento con los nombres ya resueltos: la tabla muestra el riesgo, el ciclo y el responsable por su nombre,
 * y así no necesita cruzar tres listados para dibujar una fila. Si el vínculo se perdió (el riesgo se borró), el id
 * y el nombre llegan null.
 */
public record ProcedimientoResponse(
		Long id,
		Long faseId,
		Long riesgoId,
		String riesgoDescripcion,
		Long cicloId,
		String cicloNombre,
		String procedimiento,
		Asercion asercion,
		Long responsableId,
		String responsableNombre,
		String referenciaPapelTrabajo,
		String referenciaNia,
		boolean sugeridoPorIa,
		String justificacionAceptacion,
		OffsetDateTime creadoEn,
		/** Para el bloqueo optimista al editar: se devuelve tal cual en el PUT. */
		OffsetDateTime version) {
}
