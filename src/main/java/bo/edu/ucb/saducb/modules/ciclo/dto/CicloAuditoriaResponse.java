package bo.edu.ucb.saducb.modules.ciclo.dto;

import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import java.time.OffsetDateTime;

public record CicloAuditoriaResponse(
		Long id, Long proyectoId, String nombre, String descripcion, OffsetDateTime creadoEn) {

	public static CicloAuditoriaResponse desde(CicloAuditoria c) {
		return new CicloAuditoriaResponse(c.getId(), c.getProyectoId(), c.getNombre(), c.getDescripcion(), c.getCreadoEn());
	}
}
