package bo.edu.ucb.saducb.modules.programa.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_CUENTA_PROCEDIMIENTO;
import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Alta y edición de un procedimiento del programa (5.3). Obligatorios: el procedimiento en sí y **el ciclo o la
 * cuenta, exactamente uno de los dos** (V52, B7 del Dr. Mendoza): sin ninguno, 400 en {@code cicloId}; con los dos,
 * 400 en {@code cuenta}. La cuenta es texto libre.
 *
 * <p>{@code riesgoId} tiene que ser un riesgo de la 4.3 <b>del mismo proyecto</b>, {@code cicloId} un ciclo del
 * proyecto: si no, 400 nombrando el campo. {@code responsable} es texto libre (V34): la pantalla ofrece el equipo del
 * encargo de 2.1 y los miembros del proyecto, pero puede ser alguien sin cuenta en el sistema.
 *
 * <p>{@code aserciones}: las que prueba el procedimiento, cero o más (V35); repetidas cuentan una vez.
 *
 * <p>{@code version}: solo al editar, como en {@code RiesgoRequest} (409 si no coincide). {@code sugeridoPorIa}: solo
 * al crear, al aceptar una sugerencia de la IA; al editar se ignora y el procedimiento conserva la marca.
 * {@code justificacionAceptacion}: obligatoria al aceptar una sugerencia, reglas en {@code JustificacionAceptacion}.
 */
public record ProcedimientoRequest(
		@NotBlank @Size(max = MAX_TEXTO_LARGO) String procedimiento,
		Long riesgoId,
		Long cicloId,
		@Size(max = MAX_CUENTA_PROCEDIMIENTO) String cuenta,
		List<Asercion> aserciones,
		@Size(max = 260) String responsable,
		@Size(max = 20) String referenciaPapelTrabajo,
		@Size(max = 200) String referenciaNia,
		OffsetDateTime version,
		Boolean sugeridoPorIa,
		String justificacionAceptacion,
		/** Solo al crear y con sugeridoPorIa (V54): la sugerencia aceptada no traía una norma de la base. */
		Boolean sinRespaldoNormativo) {
}
