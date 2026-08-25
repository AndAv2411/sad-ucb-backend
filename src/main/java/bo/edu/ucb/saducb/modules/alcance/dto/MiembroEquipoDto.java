package bo.edu.ucb.saducb.modules.alcance.dto;

import jakarta.validation.constraints.NotBlank;

public record MiembroEquipoDto(@NotBlank String nombre, String cargo, String responsabilidad, short orden) {
}
