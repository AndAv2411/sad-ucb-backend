package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.fase.dto.ProgresoFases;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;

/**
 * Fila del listado de proyectos y del panel.
 *
 * {@code fasesTotal}/{@code fasesAprobadas}/{@code fasesIniciadas} (2026-09-16) son conteos crudos, no un porcentaje:
 * qué cuenta como "progreso" lo decide quien lo muestra. {@code fasesIniciadas} incluye las aprobadas (es todo lo que
 * tiene {@code estado != null}).
 */
public record ProyectoListItemResponse(
		Long id,
		String nombre,
		String razonSocial,
		EstadoProyecto estado,
		String periodo,
		long fasesTotal,
		long fasesAprobadas,
		long fasesIniciadas,
		/** Nadie con rol SOCIO: ninguna sub-fase se puede aprobar (V37). */
		boolean faltaSocio,
		/** Ni GERENTE ni SUPERVISOR. Si hay socio, revisa él; si tampoco hay socio, nadie revisa (ver faltaSocio). */
		boolean faltaRevisor) {

	/** @param roles los roles del equipo del proyecto, repetidos o no */
	public static ProyectoListItemResponse desde(
			Proyecto proyecto, ProgresoFases progreso, java.util.Collection<RolProyecto> roles) {
		ProgresoFases p = progreso != null ? progreso : ProgresoFases.vacio(proyecto.getId());
		return new ProyectoListItemResponse(
				proyecto.getId(),
				proyecto.getNombre(),
				proyecto.getRazonSocial(),
				proyecto.getEstado(),
				proyecto.getPeriodo(),
				p.total(),
				p.aprobadas(),
				p.iniciadas(),
				roles.stream().noneMatch(RolProyecto::esSocio),
				roles.stream().noneMatch(RolProyecto::esRevisor));
	}
}
