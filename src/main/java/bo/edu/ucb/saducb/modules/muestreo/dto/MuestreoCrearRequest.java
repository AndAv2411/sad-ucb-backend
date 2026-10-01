package bo.edu.ucb.saducb.modules.muestreo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Un muestreo nuevo en la sub-fase: por ahora solo el nombre ("Cuentas por cobrar"); lo demás se completa después. */
public record MuestreoCrearRequest(@NotBlank @Size(max = 150) String nombre) {
}
