package bo.edu.ucb.saducb.modules.cuestionario.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Crear o editar una pregunta de la 3.1.
 *
 * <p>{@code cicloId}: solo cuenta al crear; si viene, tiene que ser un ciclo del proyecto, y si no, la pregunta queda
 * sin ciclo (V58). Al editar se ignora: la pregunta no cambia de ciclo.
 *
 * <p>{@code seccionId}: solo cuenta al crear (V61, P4); una sección del mismo ciclo, o null: sin sección. Para moverla
 * después está el reordenamiento.
 *
 * <p>{@code version}: solo cuenta al editar, como en los riesgos: la que devolvió el listado o el último guardado; si no
 * coincide, 409 «Conflicto de edición». {@code null} no compara.
 */
public record PreguntaCuestionarioRequest(
		Long cicloId, @NotBlank @Size(max = MAX_TEXTO_LARGO) String texto, OffsetDateTime version, Long seccionId) {
}
