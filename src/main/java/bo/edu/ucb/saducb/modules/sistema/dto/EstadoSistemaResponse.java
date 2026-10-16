package bo.edu.ucb.saducb.modules.sistema.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * «Estado del sistema» (V66): cada servicio con su estado y sus datos, los errores de las últimas 24 horas por origen y
 * el enlace a los registros completos (Cloud Logging en producción), si está configurado.
 */
public record EstadoSistemaResponse(
		OffsetDateTime consultadoEn,
		Servicio backend,
		Servicio baseDeDatos,
		Servicio ia,
		Map<String, Long> errores24h,
		Long consultasIa24h,
		String enlaceRegistros) {

	/**
	 * {@code estado}: {@code FUNCIONANDO}, {@code SIN_RESPUESTA} o {@code APAGADA} (solo la IA, desactivada en la
	 * configuración). {@code detalle}: una frase para la persona de IT. {@code datos}: lo que haya de cada uno (versión,
	 * inicio, migración…), en el orden en que se muestra.
	 */
	public record Servicio(String estado, String detalle, Long latenciaMs, Map<String, String> datos) {}
}
