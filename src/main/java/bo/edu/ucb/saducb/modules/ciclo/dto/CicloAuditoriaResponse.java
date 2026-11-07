package bo.edu.ucb.saducb.modules.ciclo.dto;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import java.time.OffsetDateTime;

/**
 * Con el entendimiento del ciclo de la 3.2 (V70): la narrativa del proceso, la prueba de recorrido y su versión
 * ({@code entendimientoVersion}), que se manda al editarlos y al revisar el flujograma.
 */
public record CicloAuditoriaResponse(
		Long id,
		Long proyectoId,
		String nombre,
		String descripcion,
		OffsetDateTime creadoEn,
		String narrativaProceso,
		String pruebaRecorrido,
		OffsetDateTime entendimientoVersion) {

	public static CicloAuditoriaResponse desde(CicloAuditoria c) {
		return new CicloAuditoriaResponse(
				c.getId(),
				c.getProyectoId(),
				c.getNombre(),
				c.getDescripcion(),
				c.getCreadoEn(),
				c.getNarrativaProceso(),
				c.getPruebaRecorrido(),
				c.getEntendimientoActualizadoEn());
	}
}
