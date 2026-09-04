package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProyectoResponse(
		Long id,
		String nombre,
		String razonSocial,
		LocalDate fechaInicio,
		LocalDate fechaFin,
		BigDecimal horasPresupuestadas,
		Moneda moneda,
		EstadoProyecto estado,
		String periodo,
		Long creadoPor) {

	public static ProyectoResponse desde(Proyecto proyecto) {
		return new ProyectoResponse(
				proyecto.getId(),
				proyecto.getNombre(),
				proyecto.getRazonSocial(),
				proyecto.getFechaInicio(),
				proyecto.getFechaFin(),
				proyecto.getHorasPresupuestadas(),
				proyecto.getMoneda(),
				proyecto.getEstado(),
				proyecto.getPeriodo(),
				proyecto.getCreadoPor());
	}
}
