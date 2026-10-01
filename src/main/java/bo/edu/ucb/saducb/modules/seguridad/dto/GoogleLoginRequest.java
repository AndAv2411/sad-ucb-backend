package bo.edu.ucb.saducb.modules.seguridad.dto;

import jakarta.validation.constraints.NotBlank;

/** @param credential el ID token que Google le entregó al navegador (el campo se llama así en Google Identity Services) */
public record GoogleLoginRequest(@NotBlank String credential) {
}
