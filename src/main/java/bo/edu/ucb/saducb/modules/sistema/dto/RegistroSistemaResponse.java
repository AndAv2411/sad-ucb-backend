package bo.edu.ucb.saducb.modules.sistema.dto;

import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import java.time.OffsetDateTime;

public record RegistroSistemaResponse(
		Long id,
		OffsetDateTime creadoEn,
		RegistroSistema.Origen origen,
		RegistroSistema.Nivel nivel,
		String referencia,
		String mensaje,
		String detalle,
		String ruta,
		Short estadoHttp,
		Long usuarioId,
		String usuarioNombre,
		String navegador) {

	public static RegistroSistemaResponse desde(RegistroSistema r, String usuarioNombre) {
		return new RegistroSistemaResponse(
				r.getId(),
				r.getCreadoEn(),
				r.getOrigen(),
				r.getNivel(),
				r.getReferencia(),
				r.getMensaje(),
				r.getDetalle(),
				r.getRuta(),
				r.getEstadoHttp(),
				r.getUsuarioId(),
				usuarioNombre,
				r.getNavegador());
	}
}
