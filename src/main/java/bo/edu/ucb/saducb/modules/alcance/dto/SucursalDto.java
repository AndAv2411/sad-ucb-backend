package bo.edu.ucb.saducb.modules.alcance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 150 es el largo de {@code tiempo_recurso_sucursal.nombre_sucursal} (V1__baseline.sql). */
public record SucursalDto(@NotBlank @Size(max = 150) String nombreSucursal, short orden) {
}
