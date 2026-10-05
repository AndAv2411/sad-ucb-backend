package bo.edu.ucb.saducb.modules.fase.dto;

import bo.edu.ucb.saducb.modules.fase.entity.ApartadoCompleto;
import java.time.OffsetDateTime;

/** Una marca de «Completo» (V46), con el nombre de quien la puso para mostrarlo sin buscarlo. */
public record ApartadoCompletoResponse(
		String clave, String huella, Long marcadoPor, String marcadoPorNombre, OffsetDateTime marcadoEn) {

	public static ApartadoCompletoResponse desde(ApartadoCompleto marca, String marcadoPorNombre) {
		return new ApartadoCompletoResponse(
				marca.getClave(), marca.getHuella(), marca.getMarcadoPor(), marcadoPorNombre, marca.getMarcadoEn());
	}
}
