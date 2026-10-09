package bo.edu.ucb.saducb.modules.asunto.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;
import static bo.edu.ucb.saducb.common.Limites.MAX_TITULO_ASUNTO_CLAVE;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Alta y edición de un asunto clave (5.1, V53). Solo el título es obligatorio; los tres campos se completan de a poco.
 *
 * <p>{@code version}: solo al editar, la que se leyó; si no coincide, 409 «Conflicto de edición».
 *
 * <p>{@code sugeridoPorIa} y {@code sinRespaldoNormativo}: solo al crear, al aceptar una sugerencia de la IA (V56); al
 * editar se ignoran y el asunto conserva su procedencia. {@code justificacionAceptacion}: obligatoria al aceptar una
 * sugerencia, reglas en {@code JustificacionAceptacion}.
 */
public record AsuntoClaveRequest(
		@NotBlank @Size(max = MAX_TITULO_ASUNTO_CLAVE) String titulo,
		@Size(max = MAX_TEXTO_LARGO) String practicaEmpresa,
		@Size(max = MAX_TEXTO_LARGO) String criterioNormativo,
		@Size(max = MAX_TEXTO_LARGO) String respuestaAuditor,
		OffsetDateTime version,
		@Size(max = 200) String fuente,
		Boolean sugeridoPorIa,
		String justificacionAceptacion,
		Boolean sinRespaldoNormativo) {

	/** Sin los campos de V56: el alta y la edición a mano de antes. */
	public AsuntoClaveRequest(
			String titulo, String practicaEmpresa, String criterioNormativo, String respuestaAuditor, OffsetDateTime version) {
		this(titulo, practicaEmpresa, criterioNormativo, respuestaAuditor, version, null, null, null, null);
	}
}
