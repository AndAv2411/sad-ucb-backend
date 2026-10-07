-- Notas y tareas por sub-fase (B5 del Dr. Mendoza; decisiones del autor del 2026-10-06).
--
-- Una nota la escribe un miembro para otro miembro o para sí mismo, y **solo la ven esos dos**: ni el resto del equipo
-- ni el administrador. Quien la recibe la marca como lista (y puede reabrirla). La fecha límite es opcional.
--
-- No son contenido de la sub-fase: se pueden escribir y marcar también con la sub-fase revisada o aprobada, y no la
-- pasan a «En proceso». Sirven justamente para que un revisor pida algo antes de firmar.
--
-- actualizado_en es la versión del bloqueo optimista al editar, como en las demás tablas editables.

CREATE TABLE nota_subfase (
    id              BIGSERIAL PRIMARY KEY,
    fase_id         BIGINT      NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    autor_id        BIGINT      NOT NULL REFERENCES usuario (id),
    destinatario_id BIGINT      NOT NULL REFERENCES usuario (id),
    texto           TEXT        NOT NULL,
    fecha_limite    DATE,
    lista_en        TIMESTAMPTZ,
    creada_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_nota_subfase_fase ON nota_subfase (fase_id);
-- «Mis tareas»: las que recibió cada persona, abiertas primero.
CREATE INDEX idx_nota_subfase_destinatario ON nota_subfase (destinatario_id, lista_en);
