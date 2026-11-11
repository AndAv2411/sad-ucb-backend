-- Revisión de AuditBrain, lote 2 (2026-11-11, aprobado por el Dr. Mendoza): la nota de cada miembro sale de una rúbrica
-- de cuatro criterios de 0 a 25, y la nota es su suma. Las evaluaciones anteriores quedan con la nota sola (los
-- puntajes en null), y la API sigue aceptando una nota directa.
ALTER TABLE evaluacion
    ADD COLUMN puntaje_conocimiento NUMERIC(4, 2) CHECK (puntaje_conocimiento BETWEEN 0 AND 25),
    ADD COLUMN puntaje_papeles      NUMERIC(4, 2) CHECK (puntaje_papeles BETWEEN 0 AND 25),
    ADD COLUMN puntaje_equipo       NUMERIC(4, 2) CHECK (puntaje_equipo BETWEEN 0 AND 25),
    ADD COLUMN puntaje_plazos       NUMERIC(4, 2) CHECK (puntaje_plazos BETWEEN 0 AND 25);
