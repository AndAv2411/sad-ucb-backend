package bo.edu.ucb.saducb.modules.proyecto.dto;

import static bo.edu.ucb.saducb.common.Limites.MAX_TEXTO_LARGO;

import jakarta.validation.constraints.Size;

/**
 * La declaración de independencia de quien la manda (V71). {@code conSituacion}: si informa una situación que podría
 * afectarla; entonces {@code situacion} es obligatoria. Sin situación, {@code situacion} se ignora.
 */
public record DeclaracionIndependenciaRequest(boolean conSituacion, @Size(max = MAX_TEXTO_LARGO) String situacion) {}
