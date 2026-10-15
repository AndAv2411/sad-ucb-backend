-- El llenado del cuestionario de la 3.1 (pedido P7 de la presentación del 2026-10-13): cada pregunta aprobada se
-- responde Sí, No o No aplica, y cada sección cierra con un espacio de observaciones.
--
-- Una respuesta por pregunta (la pregunta es la clave). Editar el texto de una pregunta borra su respuesta (lo hace el
-- servicio: la respuesta era a otro texto); borrar la pregunta, también (cascada).
--
-- Una observación por grupo del cuestionario: (fase, ciclo, sección), donde ciclo NULL son las preguntas sin ciclo y
-- sección NULL, las sin sección. NULLS NOT DISTINCT hace que esos NULL cuenten como un valor más (Postgres 15+): sin
-- eso, los grupos sin ciclo o sin sección admitirían varias observaciones. Borrar el ciclo o la sección la borra.

CREATE TABLE cuestionario_respuesta (
    pregunta_id    BIGINT PRIMARY KEY REFERENCES cuestionario_pregunta (id) ON DELETE CASCADE,
    fase_id        BIGINT      NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    respuesta      VARCHAR(10) NOT NULL,
    respondido_por BIGINT      NOT NULL REFERENCES usuario (id),
    respondido_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_respuesta_valor CHECK (respuesta IN ('SI', 'NO', 'NO_APLICA'))
);

CREATE INDEX idx_cuestionario_respuesta_fase ON cuestionario_respuesta (fase_id);

CREATE TABLE cuestionario_observacion (
    id              BIGSERIAL PRIMARY KEY,
    fase_id         BIGINT      NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    ciclo_id        BIGINT REFERENCES ciclo_auditoria (id) ON DELETE CASCADE,
    seccion_id      BIGINT REFERENCES cuestionario_seccion (id) ON DELETE CASCADE,
    texto           TEXT        NOT NULL,
    actualizado_por BIGINT      NOT NULL REFERENCES usuario (id),
    actualizado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_cuestionario_observacion UNIQUE NULLS NOT DISTINCT (fase_id, ciclo_id, seccion_id)
);
