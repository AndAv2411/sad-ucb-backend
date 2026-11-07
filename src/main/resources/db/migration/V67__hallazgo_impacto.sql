-- Revisión de AuditBrain del 2026-11-07 (lote 1): cada hallazgo puede indicar su impacto (bajo, medio o alto) y si es
-- una debilidad de control interno. Los dos son opcionales: los hallazgos que ya existían quedan sin impacto y sin la
-- marca.
ALTER TABLE hallazgo
    ADD COLUMN impacto                   VARCHAR(5)
        CONSTRAINT ck_hallazgo_impacto CHECK (impacto IN ('BAJO', 'MEDIO', 'ALTO')),
    ADD COLUMN debilidad_control_interno BOOLEAN NOT NULL DEFAULT false;
