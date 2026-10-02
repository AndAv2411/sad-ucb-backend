package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ProyectoCreateRequest(
		@NotBlank @Size(max = 200) String nombre,
		@NotBlank @Size(max = 200) String razonSocial,
		@NotNull LocalDate fechaInicio,
		@NotNull LocalDate fechaFin,
		@PositiveOrZero @DecimalMax(value = "999999.99", message = "no puede superar 999.999,99 horas") BigDecimal horasPresupuestadas,
		@NotNull Moneda moneda,
		@NotBlank @Pattern(regexp = "^\\d{4}-[12]$", message = "El período debe tener el formato AAAA-N, con N igual a 1 o 2 (ej. \"2026-1\")")
				String periodo,
		@NotNull RolProyecto rolCreador,
		List<MiembroRequest> miembros) {
}
