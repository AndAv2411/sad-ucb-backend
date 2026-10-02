-- Observaciones del Dr. Mendoza, 2026-10-01.

-- 2.1: el enfoque de la auditoría (basado en riesgos, sustantivo, de cumplimiento...), junto al objetivo y el
-- alcance. Texto libre, como los otros campos de 2.1.
ALTER TABLE alcance_objetivo ADD COLUMN enfoque_auditoria TEXT;

-- 4.3: por qué ese impacto y esa probabilidad. Distinta de justificacion_aceptacion, que explica por qué se aceptó
-- una sugerencia de la IA.
ALTER TABLE riesgo ADD COLUMN justificacion_nivel TEXT;
