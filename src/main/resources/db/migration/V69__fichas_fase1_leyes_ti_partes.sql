-- Revisión de AuditBrain del 2026-11-07 (lote 1): tres apartados nuevos en las fichas de la fase 1, todos opcionales.
-- 1.1: el cumplimiento de leyes y regulaciones (NIA 250), distinto del marco regulatorio: qué normas aplican frente al
-- riesgo de incumplirlas. 1.2: el entorno de tecnología de la información y las partes relacionadas (NIA 315 y 550).
ALTER TABLE entorno_externo
    ADD COLUMN cumplimiento_leyes TEXT;

ALTER TABLE naturaleza_entidad
    ADD COLUMN entorno_ti          TEXT,
    ADD COLUMN partes_relacionadas TEXT;
