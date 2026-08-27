package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.ManejoRiesgo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RiesgoRequest(
		@NotBlank String descripcion,
		@Size(max = 60) String categoria,
		ManejoRiesgo manejoRiesgo,
		@Min(1) @Max(5) Short impacto,
		@Min(1) @Max(5) Short probabilidad,
		String estrategiaControl,
		String comentarios,
		@Size(max = 50) String referenciaNia) {
}
