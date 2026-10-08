package bo.edu.ucb.saducb.modules.programa.dto;

import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import java.time.OffsetDateTime;
import java.util.List;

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
		/** La cuenta, si no va en un ciclo (V52). Uno de los dos; los dos en null solo en los anteriores a V52 o si se borró el ciclo. */
		String cuenta,
		String procedimiento,
		/** En el orden del enum; vacía si no se indicó ninguna. */
		List<Asercion> aserciones,
		/** Texto, tal como se eligió ("Nombre · Cargo"); null sin asignar. */
		String responsable,
		String referenciaPapelTrabajo,
		String referenciaNia,
		boolean sugeridoPorIa,
		/** Aceptado de una sugerencia sin respaldo normativo (V54); false en uno cargado a mano. */
		boolean sinRespaldoNormativo,
		String justificacionAceptacion,
		OffsetDateTime creadoEn,
		/** Para el bloqueo optimista al editar: se devuelve tal cual en el PUT. */
		OffsetDateTime version) {
}
