package bo.edu.ucb.saducb.modules.muestreo.dto;

import java.math.BigDecimal;

/** Respuesta de POST /muestreo/poblacion: lo que se pudo determinar del archivo recién importado. */
public record PoblacionResumenResponse(String poblacionNombre, Integer totalRegistrosPoblacion, BigDecimal totalMontoPoblacion) {
}
