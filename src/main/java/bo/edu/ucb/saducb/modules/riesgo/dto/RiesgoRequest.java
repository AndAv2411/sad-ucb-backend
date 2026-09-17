package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.ManejoRiesgo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * {@code version}: solo cuenta al editar (PUT). La que devolvió el listado o el último guardado; si no coincide con
 * la actual → 409 "Conflicto de edición" sin escribir nada. {@code null} no compara. Al crear se ignora.
 */
public record RiesgoRequest(
		@NotBlank String descripcion,
		@Size(max = 60) String categoria,
		ManejoRiesgo manejoRiesgo,
		@Min(1) @Max(5) Short impacto,
		@Min(1) @Max(5) Short probabilidad,
		String estrategiaControl,
		String comentarios,
		@Size(max = 50) String referenciaNia,
		OffsetDateTime version) {
}
