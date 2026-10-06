-- Las preguntas del cuestionario de control interno de la 3.1, por ciclo (B4 del Dr. Mendoza, decisiones del autor del
-- 2026-10-01). Cada pregunta la aprueba o la rechaza, con motivo, un gerente, un supervisor o el socio; sin respuestas
-- Sí / No / No aplica: se revisa la pregunta, no se responde. Los archivos de cuestionario de la 3.1 se mantienen.
--
-- Estados: PENDIENTE (recién escrita, o editada después de revisarla), APROBADA y RECHAZADA (con su motivo). Una
-- rechazada se corrige y vuelve a PENDIENTE. Las firmas de la sub-fase dependen de esto (FaseService): «Preparado» no
-- se puede con preguntas rechazadas, y «Revisado» y «Aprobado» no se pueden con pendientes o rechazadas.
--
-- ciclo_id en cascada, a diferencia de evidencia.ciclo_id (SET NULL): una pregunta sin ciclo no tiene dónde mostrarse,
-- y una pendiente o rechazada que no se ve bloquearía las firmas sin que nadie pudiera corregirla. Por eso el ciclo no
-- se puede borrar si tiene preguntas y la 3.1 está revisada o aprobada (CicloAuditoriaService).
--
-- actualizado_en es la versión del bloqueo optimista, como en riesgo.

CREATE TABLE cuestionario_pregunta (
    id             BIGSERIAL PRIMARY KEY,
    fase_id        BIGINT      NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    ciclo_id       BIGINT      NOT NULL REFERENCES ciclo_auditoria (id) ON DELETE CASCADE,
    texto          TEXT        NOT NULL,
    estado         VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    motivo_rechazo TEXT,
    revisado_por   BIGINT REFERENCES usuario (id),
    revisado_en    TIMESTAMPTZ,
    creado_por     BIGINT      NOT NULL REFERENCES usuario (id),
    creado_en      TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_pregunta_estado CHECK (estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
    CONSTRAINT ck_pregunta_motivo CHECK (estado <> 'RECHAZADA' OR motivo_rechazo IS NOT NULL)
);

CREATE INDEX idx_cuestionario_pregunta_fase ON cuestionario_pregunta (fase_id, ciclo_id);
CREATE INDEX idx_cuestionario_pregunta_ciclo ON cuestionario_pregunta (ciclo_id);
