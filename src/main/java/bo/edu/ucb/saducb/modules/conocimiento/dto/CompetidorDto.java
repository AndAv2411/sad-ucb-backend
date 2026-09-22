package bo.edu.ucb.saducb.modules.conocimiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 200 es el largo de {@code entorno_externo_competidor.razon_social} (V1__baseline.sql). */
public record CompetidorDto(@NotBlank @Size(max = 200) String razonSocial, short orden) {
}
