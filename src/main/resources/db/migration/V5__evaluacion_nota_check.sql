-- Escala de la nota de evaluación académica: 0-100 (decisión confirmada con el usuario, resuelve
-- HANDOFF.md §14.6). NUMERIC(4,2) del baseline solo llega a 99.99 — se amplía a NUMERIC(5,2) para
-- poder representar 100.00 exacto, antes de agregar el CHECK. Migración aditiva: no modifica
-- V1__baseline.sql (el tipo cambia en tiempo de ejecución vía esta migración, no en el archivo base).

ALTER TABLE evaluacion ALTER COLUMN nota TYPE NUMERIC(5, 2);

ALTER TABLE evaluacion ADD CONSTRAINT evaluacion_nota_check CHECK (nota BETWEEN 0 AND 100);
