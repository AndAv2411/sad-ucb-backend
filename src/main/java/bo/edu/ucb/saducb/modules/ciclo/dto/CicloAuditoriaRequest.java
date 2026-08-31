package bo.edu.ucb.saducb.modules.ciclo.dto;

import jakarta.validation.constraints.NotBlank;

public record CicloAuditoriaRequest(@NotBlank String nombre, String descripcion) {
}
