package bo.edu.ucb.saducb.modules.hallazgo.dto;

import jakarta.validation.constraints.NotNull;

/** Vincular a un hallazgo un archivo ya subido en una sub-fase del mismo proyecto (V65, P6). */
public record VincularArchivoRequest(@NotNull Long evidenciaId) {}
