package bo.edu.ucb.saducb.modules.muestreo.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Lo que decide el auditor sobre un muestreo (V39): el nombre, la ficha de la prueba y los parámetros del sorteo, los
 * mismos que pide el "Random Record Sampling" de IDEA. No hay cálculo detrás: el tamaño lo escribe el auditor.
 *
 * <p>Cambiar un parámetro del sorteo (tamaño, semilla, rango o duplicados) deja sin efecto el sorteo vigente; cambiar
 * solo la ficha o el nombre, no.
 *
 * @param semilla la del generador; {@code null} la genera el sistema al sortear. Para reproducir una muestra, la misma
 *     que se usó entonces. El tope es el mayor entero exacto de JavaScript, para que la pantalla no la redondee
 * @param registroDesde primer número de registro que entra al sorteo; {@code null} = el primero
 * @param registroHasta último; {@code null} = el último
 * @param permitirDuplicados {@code null} = no, como en IDEA
 * @param version la del último GET/PUT: si no coincide, 409 sin escribir nada; {@code null} no compara
 */
public record MuestreoConfiguracionRequest(
		@NotBlank @Size(max = 150) String nombre,
		@Size(max = 5000) String finalidadPrueba,
		@Size(max = 5000) String cuentaExaminada,
		@Size(max = 5000) String objetivoPrueba,
		@Size(max = 5000) String poblacionProbada,
		@Size(max = 5000) String unidadMuestreo,
		@Size(max = 5000) String procedimiento,
		@Size(max = 5000) String definicionError,
		@Size(max = 5000) String justificacion,
		@Positive Integer tamanoMuestra,
		@PositiveOrZero @Max(9_007_199_254_740_991L) Long semilla,
		@Positive Integer registroDesde,
		@Positive Integer registroHasta,
		Boolean permitirDuplicados,
		OffsetDateTime version) {
}
