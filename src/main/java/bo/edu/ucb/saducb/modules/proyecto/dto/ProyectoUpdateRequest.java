package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProyectoUpdateRequest(
		@NotBlank @Size(max = 200) String nombre,
		@NotBlank @Size(max = 200) String razonSocial,
		@NotNull LocalDate fechaInicio,
		@NotNull LocalDate fechaFin,
		@PositiveOrZero BigDecimal horasPresupuestadas,
		@NotNull Moneda moneda) {
}
