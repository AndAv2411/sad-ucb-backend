package bo.edu.ucb.saducb.security;

import java.time.OffsetDateTime;

public record TokenGenerado(String valor, String jti, OffsetDateTime expiraEn) {
}
