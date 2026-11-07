-- Revisión de AuditBrain del 2026-11-07 (lote 1), NIA 320 y 450: la justificación escrita del punto de referencia y
-- del porcentaje elegidos, y el umbral de errores claramente insignificantes, como porcentaje (en fracción, como los
-- demás: 0,05 = 5 %) de la materialidad global. Todo opcional: las materialidades que ya existían quedan sin ellos.
ALTER TABLE materialidad
    ADD COLUMN justificacion              TEXT,
    ADD COLUMN porcentaje_insignificante  NUMERIC(5,4),
    ADD COLUMN valor_insignificante       NUMERIC(14,2);
