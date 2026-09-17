-- Modelo de riesgo de auditoría (NIA 200/315/330) en la sub-fase 4.3.
--
-- La matriz ya valoraba impacto y probabilidad, que es exactamente como la NIA 315 valora el
-- RIESGO INHERENTE (magnitud y verosimilitud del hecho, antes de considerar los controles): esa
-- banda se deriva de puntuacion y no se guarda. Lo que faltaba era el RIESGO DE CONTROL, que sí es
-- una valoración nueva del auditor, y el RIESGO DE DETECCIÓN aceptado.
--
-- El riesgo de incorrección material tampoco se guarda: es función pura de inherente x control
-- (ver ModeloRiesgoAuditoria). Guardar un derivado abre la puerta a que quede desincronizado, y
-- ninguna consulta lo necesita en SQL. El de detección sí se guarda porque no es un derivado: el
-- sistema lo sugiere y el auditor puede apartarse, igual que el redondeo de la materialidad.
--
-- Ambas columnas son NULL: los riesgos ya cargados no están valorados con este modelo y siguen
-- siendo válidos, igual que un riesgo se puede anotar antes de puntuar impacto y probabilidad.
-- Mismo vocabulario que muestreo.riesgo_incorreccion_material a propósito: el nivel de 4.3 se
-- ofrece para copiar al cuestionario de muestreo de 4.2.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE riesgo ADD COLUMN riesgo_control VARCHAR(20)
    CHECK (riesgo_control IN ('ALTO', 'MODERADO', 'BAJO'));

ALTER TABLE riesgo ADD COLUMN riesgo_deteccion VARCHAR(20)
    CHECK (riesgo_deteccion IN ('ALTO', 'MODERADO', 'BAJO'));

COMMENT ON COLUMN riesgo.riesgo_control IS 'Posibilidad de que los controles de la entidad no eviten ni detecten el riesgo. Lo valora el auditor';
COMMENT ON COLUMN riesgo.riesgo_deteccion IS 'Riesgo de detección aceptado. El sistema lo sugiere como inverso del riesgo de incorrección material, pero el auditor puede apartarse';
