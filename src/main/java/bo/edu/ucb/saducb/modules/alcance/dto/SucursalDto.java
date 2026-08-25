package bo.edu.ucb.saducb.modules.alcance.dto;

import jakarta.validation.constraints.NotBlank;

public record SucursalDto(@NotBlank String nombreSucursal, short orden) {
}
