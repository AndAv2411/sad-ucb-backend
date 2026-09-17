package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.ManejoRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * {@code riesgoControl} y {@code riesgoDeteccion}: el modelo de riesgo de auditoría (ver {@code
 * ModeloRiesgoAuditoria}). Son opcionales, como impacto y probabilidad — un riesgo se anota antes de valorarlo. El
 * riesgo inherente y el de incorrección material <b>no se reciben</b>: se derivan.
 *
 * <p>{@code version}: solo cuenta al editar (PUT). La que devolvió el listado o el último guardado; si no coincide con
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
		NivelRiesgo riesgoControl,
		NivelRiesgo riesgoDeteccion,
		OffsetDateTime version) {
}
