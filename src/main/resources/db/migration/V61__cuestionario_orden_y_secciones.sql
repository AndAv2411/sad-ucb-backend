-- Orden y secciones del cuestionario de la 3.1 (pedidos de la presentación del 2026-10-13, P3 y P4).
--
-- P3: las preguntas de un ciclo se reordenan arrastrándolas y llevan un número que se recalcula solo. El número no se
-- guarda: sale del orden. Hasta ahora el orden era el de creación; el relleno lo reproduce tal cual, por ciclo (las
-- sin ciclo forman su propio grupo: PARTITION BY trata los NULL como uno solo).
--
-- P4: dentro de cada ciclo, las preguntas se agrupan en secciones, que también tienen orden. Una sección es de un
-- ciclo, o de las preguntas sin ciclo (ciclo_id NULL). Borrar una sección no borra sus preguntas: quedan sin sección,
-- con su revisión. El llenado del cuestionario (P7) guardará las observaciones por sección.
--
-- Sin restricción única sobre `orden`: un reordenamiento reescribe muchas filas a la vez; se ordena por (orden, id).

CREATE TABLE cuestionario_seccion (
    id             BIGSERIAL PRIMARY KEY,
    fase_id        BIGINT       NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    ciclo_id       BIGINT REFERENCES ciclo_auditoria (id) ON DELETE CASCADE,
    nombre         VARCHAR(200) NOT NULL,
    orden          INT          NOT NULL,
    creado_por     BIGINT       NOT NULL REFERENCES usuario (id),
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_cuestionario_seccion_fase ON cuestionario_seccion (fase_id, ciclo_id);
CREATE INDEX idx_cuestionario_seccion_ciclo ON cuestionario_seccion (ciclo_id);

ALTER TABLE cuestionario_pregunta
    ADD COLUMN seccion_id BIGINT REFERENCES cuestionario_seccion (id) ON DELETE SET NULL,
    ADD COLUMN orden      INT;

UPDATE cuestionario_pregunta p
SET orden = o.n
FROM (SELECT id, row_number() OVER (PARTITION BY fase_id, ciclo_id ORDER BY creado_en, id) AS n
      FROM cuestionario_pregunta) o
WHERE o.id = p.id;

ALTER TABLE cuestionario_pregunta ALTER COLUMN orden SET NOT NULL;

CREATE INDEX idx_cuestionario_pregunta_seccion ON cuestionario_pregunta (seccion_id);
