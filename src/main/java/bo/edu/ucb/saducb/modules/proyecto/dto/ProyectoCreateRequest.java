package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
		@PositiveOrZero BigDecimal horasPresupuestadas,
		@NotNull Moneda moneda,
		@NotNull RolProyecto rolCreador,
		List<MiembroRequest> miembros) {
}
