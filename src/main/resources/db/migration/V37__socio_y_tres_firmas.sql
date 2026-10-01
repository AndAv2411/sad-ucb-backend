-- Observación de auditoría tras la presentación del 2026-09-30: rol SOCIO y tres firmas por sub-fase.
--
--   Elaborado (PREPARADO)  → cualquier miembro del equipo
--   Revisado  (REVISADO)   → GERENTE o SUPERVISOR
--   Aprobado  (APROBADO)   → SOCIO; sigue siendo terminal
--
-- Observar lo pueden hacer los revisores y el socio, desde PREPARADO o REVISADO. Quien elaboró puede revisar: la
-- separación la sostiene el registro de quién hizo cada cosa, que queda a la vista (decisión del usuario).

-- 1. El rol nuevo.
ALTER TABLE proyecto_miembro DROP CONSTRAINT proyecto_miembro_rol_check;
ALTER TABLE proyecto_miembro ADD CONSTRAINT proyecto_miembro_rol_check
    CHECK (rol IN ('SOCIO', 'GERENTE', 'SUPERVISOR', 'SENIOR', 'JUNIOR'));

-- 2. El estado nuevo, entre PREPARADO y APROBADO.
ALTER TABLE fase DROP CONSTRAINT fase_estado_check;
ALTER TABLE fase ADD CONSTRAINT fase_estado_check
    CHECK (estado IN ('PREPARADO', 'REVISADO', 'APROBADO', 'OBSERVADO'));

-- 3. Una firma por paso. revisado_por/en queda para la revisión (REVISADO); hasta hoy también la escribían aprobar y
--    observar, que ahora tienen sus propias columnas.
ALTER TABLE fase ADD COLUMN aprobado_por BIGINT REFERENCES usuario(id);
ALTER TABLE fase ADD COLUMN aprobado_en TIMESTAMPTZ;
ALTER TABLE fase ADD COLUMN observado_por BIGINT REFERENCES usuario(id);
ALTER TABLE fase ADD COLUMN observado_en TIMESTAMPTZ;

-- Lo aprobado antes de hoy lo aprobó un gerente o supervisor en un solo paso: revisó y aprobó a la vez. Queda como
-- las dos firmas de la misma persona, que es lo que pasó.
UPDATE fase SET aprobado_por = revisado_por, aprobado_en = revisado_en WHERE estado = 'APROBADO';

-- Lo observado: quien observó pasa a su columna; la sub-fase no quedó revisada.
UPDATE fase
SET observado_por = revisado_por, observado_en = revisado_en, revisado_por = NULL, revisado_en = NULL
WHERE estado = 'OBSERVADO';
