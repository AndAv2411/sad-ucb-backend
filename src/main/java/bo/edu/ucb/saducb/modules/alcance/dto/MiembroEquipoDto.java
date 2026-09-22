package bo.edu.ucb.saducb.modules.alcance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Los tres topes son los de {@code equipo_encargo} (V1__baseline.sql). */
public record MiembroEquipoDto(
		@NotBlank @Size(max = 150) String nombre,
		@Size(max = 100) String cargo,
		@Size(max = 255) String responsabilidad,
		short orden) {
}
