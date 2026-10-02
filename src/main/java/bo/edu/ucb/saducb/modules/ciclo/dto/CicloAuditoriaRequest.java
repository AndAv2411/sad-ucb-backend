package bo.edu.ucb.saducb.modules.ciclo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CicloAuditoriaRequest(@NotBlank @Size(max = 150) String nombre, @Size(max = 5000) String descripcion) {
}
