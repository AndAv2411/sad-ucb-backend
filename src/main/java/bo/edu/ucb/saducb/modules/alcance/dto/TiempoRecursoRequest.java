package bo.edu.ucb.saducb.modules.alcance.dto;

import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * No tiene campos de texto propios: el único que había vive en {@link SucursalDto}, y el
 * {@code @Valid} de abajo es lo que hace que sus anotaciones se evalúen — ver la nota de
 * {@code EntornoExternoRequest}.
 */
public record TiempoRecursoRequest(
		@PositiveOrZero @DecimalMax(value = "9999999999.99", message = "no puede superar 9.999.999.999,99") BigDecimal presupuesto,
		Moneda moneda,
		LocalDate fechaInicio,
		LocalDate fechaFin,
		LocalDate fechaTrabajoCampoInicio,
		LocalDate fechaTrabajoCampoFin,
		LocalDate fechaReunionCierreGerencia,
		@Valid List<SucursalDto> sucursales,
		List<TipoEntregable> entregables,
		OffsetDateTime version) {
}
