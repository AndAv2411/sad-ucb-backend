package bo.edu.ucb.saducb.modules.actividad.dto;

import bo.edu.ucb.saducb.modules.actividad.entity.GrupoActividad;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Una entrada de la bitácora del proyecto, como la lee el equipo. {@code faseCodigo}, {@code faseNombre} y
 * {@code usuarioNombre} se resuelven por página; {@code detalle} es un objeto con lo que dice {@link TipoActividad}.
 * {@code reconstruida}: armada por V59 con lo que la base ya guardaba, no registrada en el momento.
 */
public record ActividadProyectoResponse(
		Long id,
		TipoActividad tipo,
		GrupoActividad grupo,
		Long faseId,
		String faseCodigo,
		String faseNombre,
		Long usuarioId,
		String usuarioNombre,
		Map<String, Object> detalle,
		boolean reconstruida,
		OffsetDateTime creadoEn) {
}
