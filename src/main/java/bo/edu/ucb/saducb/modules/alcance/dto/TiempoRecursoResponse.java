package bo.edu.ucb.saducb.modules.alcance.dto;

import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record TiempoRecursoResponse(
		BigDecimal presupuesto,
		Moneda moneda,
		LocalDate fechaInicio,
		LocalDate fechaFin,
		LocalDate fechaTrabajoCampoInicio,
		LocalDate fechaTrabajoCampoFin,
		LocalDate fechaReunionCierreGerencia,
		List<SucursalDto> sucursales,
		List<TipoEntregable> entregables,
		OffsetDateTime version) {

	public static TiempoRecursoResponse vacio() {
		return new TiempoRecursoResponse(null, null, null, null, null, null, null, List.of(), List.of(), null);
	}
}
