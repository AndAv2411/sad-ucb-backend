package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;

public record ProyectoListItemResponse(
		Long id, String nombre, String razonSocial, EstadoProyecto estado, String periodo) {

	public static ProyectoListItemResponse desde(Proyecto proyecto) {
		return new ProyectoListItemResponse(
				proyecto.getId(),
				proyecto.getNombre(),
				proyecto.getRazonSocial(),
				proyecto.getEstado(),
				proyecto.getPeriodo());
	}
}
