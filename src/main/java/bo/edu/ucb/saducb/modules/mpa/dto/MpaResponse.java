package bo.edu.ucb.saducb.modules.mpa.dto;

import java.time.OffsetDateTime;

public record MpaResponse(boolean bloqueado, OffsetDateTime fechaBloqueo) {

	public static MpaResponse vacio() {
		return new MpaResponse(false, null);
	}
}
