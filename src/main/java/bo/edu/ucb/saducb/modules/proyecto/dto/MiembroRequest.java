package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import jakarta.validation.constraints.NotNull;

public record MiembroRequest(@NotNull Long usuarioId, @NotNull RolProyecto rol) {
}
