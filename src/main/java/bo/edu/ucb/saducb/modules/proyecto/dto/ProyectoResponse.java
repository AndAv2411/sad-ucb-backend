package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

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
		Long creadoPor,
		// Cuándo se creó el proyecto en el sistema (2026-09-24). Es un instante (TIMESTAMPTZ), no una fecha de
		// calendario como fechaInicio: el cliente tiene que convertirlo a su zona antes de mostrarlo.
		OffsetDateTime creadoEn) {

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
				proyecto.getCreadoPor(),
				proyecto.getCreadoEn());
	}
}
