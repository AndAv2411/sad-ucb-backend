-- Devolver y reasignar tareas (B5, decisión del autor del 2026-10-06): quien escribió una tarea puede **devolverla**
-- cuando el otro la marcó como lista (vuelve a «Pendiente», con un motivo obligatorio) y **reasignarla** a otro miembro
-- (motivo opcional). Quien la recibe no la rechaza: si no le corresponde, se lo dice con una nota a quien se la dio.
--
-- Cada vuelta queda acá, para que se entienda la historia de la tarea («Devuelta por Ana: falta la circular de la
-- ASFI», «Reasignada de Bruno a Carla»). La nota sigue siendo privada entre quien la escribió y quien la tiene ahora:
-- quien la tenía antes deja de verla.

CREATE TABLE nota_evento (
    id         BIGSERIAL PRIMARY KEY,
    nota_id    BIGINT      NOT NULL REFERENCES nota_subfase (id) ON DELETE CASCADE,
    tipo       VARCHAR(20) NOT NULL,
    motivo     TEXT,
    de_id      BIGINT      NOT NULL REFERENCES usuario (id),
    a_id       BIGINT      NOT NULL REFERENCES usuario (id),
    actor_id   BIGINT      NOT NULL REFERENCES usuario (id),
    creado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_nota_evento_tipo CHECK (tipo IN ('DEVUELTA', 'REASIGNADA')),
    CONSTRAINT ck_nota_evento_motivo CHECK (tipo <> 'DEVUELTA' OR motivo IS NOT NULL)
);

CREATE INDEX idx_nota_evento_nota ON nota_evento (nota_id, creado_en);
