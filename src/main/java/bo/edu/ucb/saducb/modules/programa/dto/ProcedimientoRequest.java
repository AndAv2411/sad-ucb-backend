package bo.edu.ucb.saducb.modules.programa.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Alta y edición de un procedimiento del programa (5.1). Lo único obligatorio es el procedimiento en sí.
 *
 * <p>{@code riesgoId} tiene que ser un riesgo de la 4.3 <b>del mismo proyecto</b>, {@code cicloId} un ciclo del
 * proyecto y {@code responsableId} un miembro: si no, 400 nombrando el campo.
 *
 * <p>{@code version}: solo al editar, como en {@code RiesgoRequest} (409 si no coincide). {@code sugeridoPorIa}: solo
 * al crear, al aceptar una sugerencia de la IA; al editar se ignora y el procedimiento conserva la marca.
 * {@code justificacionAceptacion}: obligatoria al aceptar una sugerencia, reglas en {@code JustificacionAceptacion}.
 */
public record ProcedimientoRequest(
		@NotBlank @Size(max = MAX_TEXTO_LARGO) String procedimiento,
		Long riesgoId,
		Long cicloId,
		Asercion asercion,
		Long responsableId,
		@Size(max = 20) String referenciaPapelTrabajo,
		@Size(max = 50) String referenciaNia,
		OffsetDateTime version,
		Boolean sugeridoPorIa,
		String justificacionAceptacion) {
}
