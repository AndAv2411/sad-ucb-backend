-- Asuntos clave de auditoría de la sub-fase 5.1 (B7 del Dr. Mendoza, 2026-10-08).
--
-- La 5.1 existe desde V36 (2026-09-30) sin formulario. El autor definió con los docentes el 2026-10-01 que son
-- **varios por proyecto**, cada uno con un título y tres campos: lo que hace la empresa, lo que dice la norma y lo que
-- hace el auditor. Solo el título es obligatorio: los tres campos se escriben de a poco, y la pantalla dice cuáles
-- faltan. Mismo patrón que el programa de la 5.3 (V33): una fila por asunto, colgada de la sub-fase, con versión.

CREATE TABLE asunto_clave (
    id                  BIGSERIAL PRIMARY KEY,
    fase_id             BIGINT NOT NULL REFERENCES fase(id) ON DELETE CASCADE,
    titulo              VARCHAR(200) NOT NULL,
    practica_empresa    TEXT,
    criterio_normativo  TEXT,
    respuesta_auditor   TEXT,
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_asunto_clave_fase ON asunto_clave(fase_id);
