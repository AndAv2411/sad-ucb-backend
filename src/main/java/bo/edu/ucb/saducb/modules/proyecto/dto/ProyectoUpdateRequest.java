package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProyectoUpdateRequest(
		@NotBlank @Size(max = 200) String nombre,
		@NotBlank @Size(max = 200) String razonSocial,
		@NotNull LocalDate fechaInicio,
		@NotNull LocalDate fechaFin,
		@PositiveOrZero @DecimalMax(value = "999999.99", message = "no puede superar 999.999,99 horas") BigDecimal horasPresupuestadas,
		@NotNull Moneda moneda,
		// Opcional a propósito (a diferencia de ProyectoCreateRequest): un proyecto anterior a este
		// concepto tiene periodo=null y debe poder seguir editándose sin forzarle una cohorte
		// inventada. Si se manda un valor, igual tiene que cumplir el formato.
		@Pattern(regexp = "^\\d{4}-[12]$", message = "El período debe tener el formato AAAA-N, con N igual a 1 o 2 (ej. \"2026-1\")")
				String periodo) {
}
