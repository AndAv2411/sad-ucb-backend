-- Revisión de AuditBrain, lote 2 (2026-11-11, aprobado por el Dr. Mendoza): factores de riesgo de fraude de la NIA 240
-- en la sub-fase 4.3. Una evaluación por sub-fase: la respuesta de cada factor (SI, NO o NO_APLICA) y su observación,
-- por código del catálogo FactorFraude, y la conclusión del equipo. Los factores sin responder no se guardan.
CREATE TABLE evaluacion_fraude (
    id             BIGSERIAL PRIMARY KEY,
    fase_id        BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    respuestas     JSONB NOT NULL DEFAULT '{}'::jsonb,
    conclusion     TEXT,
    actualizado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);
