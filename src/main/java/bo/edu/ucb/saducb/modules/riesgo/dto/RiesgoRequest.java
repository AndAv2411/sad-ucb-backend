package bo.edu.ucb.saducb.modules.riesgo.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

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
 * <p>{@code cicloId}: un ciclo de auditoría <b>del mismo proyecto</b> (V35); si no, 400 nombrando el campo.
 *
 * <p>{@code version}: solo cuenta al editar (PUT). La que devolvió el listado o el último guardado; si no coincide con
 * la actual → 409 "Conflicto de edición" sin escribir nada. {@code null} no compara. Al crear se ignora.
 *
 * <p>{@code sugeridoPorIa}: solo cuenta al crear. {@code true} cuando el estudiante acepta una sugerencia de la IA
 * (con o sin editarla). Es una marca de <b>procedencia</b>, no de aceptación: al editar se ignora y el riesgo la
 * conserva para siempre, para que el docente vea qué vino de la IA (HANDOFF.md §7). {@code null} = {@code false}.
 *
 * <p>{@code justificacionAceptacion}: por qué se acepta la sugerencia. Obligatoria al crear con {@code sugeridoPorIa};
 * reglas en {@code JustificacionAceptacion}.
 */
public record RiesgoRequest(
		@NotBlank @Size(max = MAX_TEXTO_LARGO) String descripcion,
		Long cicloId,
		ManejoRiesgo manejoRiesgo,
		@Min(1) @Max(5) Short impacto,
		@Min(1) @Max(5) Short probabilidad,
		@Size(max = MAX_TEXTO_LARGO) String estrategiaControl,
		@Size(max = MAX_TEXTO_LARGO) String comentarios,
		@Size(max = MAX_TEXTO_LARGO) String justificacionNivel,
		@Size(max = 200) String referenciaNia,
		NivelRiesgo riesgoControl,
		NivelRiesgo riesgoDeteccion,
		OffsetDateTime version,
		Boolean sugeridoPorIa,
		String justificacionAceptacion,
		/** Solo al crear y con sugeridoPorIa (V54): la sugerencia aceptada no traía una norma de la base. */
		Boolean sinRespaldoNormativo) {
}
