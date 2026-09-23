package bo.edu.ucb.saducb.modules.mpa.dto;

import java.time.OffsetDateTime;

/**
 * @param advertencia sub-fases anteriores sin empezar. {@code null} cuando no hay ninguna, que es el caso normal:
 *     asi la pantalla solo tiene que preguntar si vino algo, sin mirar si una lista esta vacia.
 */
public record MpaResponse(boolean bloqueado, OffsetDateTime fechaBloqueo, AdvertenciaFasesPrevias advertencia) {
}
