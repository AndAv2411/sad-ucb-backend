package bo.edu.ucb.saducb.common;

import bo.edu.ucb.saducb.common.exception.FechasInvalidasException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Techo y piso de las fechas de un encargo (pedido del autor, 2026-10-01). Antes se podía crear un proyecto del año
 * 0001 o que terminaba en 9999.
 *
 * <ul>
 *   <li>Ninguna fecha antes del {@link #PISO} ni más de {@value #ANIOS_HACIA_ADELANTE} años después de hoy.
 *   <li>Un rango —el encargo, el trabajo de campo— no dura más de {@value #DURACION_MAXIMA_ANIOS} años.
 * </ul>
 *
 * <p>Los mismos números están en {@code src/lib/fecha.ts} del frontend; si se cambian, en los dos lugares.
 */
public final class FechasRazonables {

	public static final LocalDate PISO = LocalDate.of(2000, 1, 1);
	public static final int ANIOS_HACIA_ADELANTE = 10;
	public static final int DURACION_MAXIMA_ANIOS = 5;

	private static final ZoneId BOLIVIA = ZoneId.of("America/La_Paz");
	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private FechasRazonables() {}

	/** Hoy en Bolivia: la fecha de calendario con la que se comparan las de la base, sin importar la zona del servidor. */
	public static LocalDate hoy() {
		return LocalDate.now(BOLIVIA);
	}

	public static LocalDate techo() {
		return LocalDate.now(BOLIVIA).plusYears(ANIOS_HACIA_ADELANTE);
	}

	/** Una fecha suelta: {@code null} es válida (la pantalla se llena de a poco). */
	public static void validar(String campo, LocalDate fecha) {
		if (fecha == null) {
			return;
		}
		if (fecha.isBefore(PISO)) {
			throw new FechasInvalidasException(campo + " no puede ser anterior al " + FORMATO.format(PISO) + ".");
		}
		LocalDate techo = techo();
		if (fecha.isAfter(techo)) {
			throw new FechasInvalidasException(campo + " no puede ser posterior al " + FORMATO.format(techo) + ".");
		}
	}

	/**
	 * Una fecha que se fija de hoy en adelante (2026-10-13, la fecha límite de una nota): no puede ser anterior a hoy, salvo
	 * que sea la que ya estaba guardada ({@code yaFijada}). Así una nota vencida se puede seguir editando sin tocar su
	 * fecha. {@code null} es válida.
	 */
	public static void validarDesdeHoy(String campo, LocalDate fecha, LocalDate yaFijada) {
		validar(campo, fecha);
		if (fecha != null && !fecha.equals(yaFijada) && fecha.isBefore(hoy())) {
			throw new FechasInvalidasException(campo + " no puede ser anterior a hoy.");
		}
	}

	/** Un rango completo: cada punta en su ventana y no más largo que el máximo. El orden lo valida quien llama. */
	public static void validarRango(String rango, String campoInicio, LocalDate inicio, String campoFin, LocalDate fin) {
		validar(campoInicio, inicio);
		validar(campoFin, fin);
		if (inicio != null && fin != null && fin.isAfter(inicio.plusYears(DURACION_MAXIMA_ANIOS))) {
			throw new FechasInvalidasException(rango + " no puede durar más de " + DURACION_MAXIMA_ANIOS + " años.");
		}
	}
}
