package bo.edu.ucb.saducb.modules.sistema.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Un error del navegador que reporta el frontend (V66). Los topes son holgados a propósito: el servicio recorta a lo
 * que guarda (1000, 8000 y 500 caracteres) en lugar de rechazar un reporte largo.
 */
public record ErrorClienteRequest(
		@NotBlank @Size(max = 4000) String mensaje,
		@Size(max = 32000) String detalle,
		@Size(max = 2000) String ruta) {}
