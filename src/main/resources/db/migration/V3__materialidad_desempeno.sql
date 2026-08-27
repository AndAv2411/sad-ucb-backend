-- La tabla materialidad del baseline solo modela el paso 1 del cálculo (materialidad global).
-- Estas columnas agregan el paso 2 (materialidad de desempeño: % sobre la materialidad global
-- ya redondeada, típicamente 70-80%, con su propio redondeo manual del auditor).
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE materialidad
    ADD COLUMN porcentaje_desempeno       NUMERIC(5,2),
    ADD COLUMN valor_desempeno_calculado  NUMERIC(14,2),
    ADD COLUMN valor_desempeno_redondeado NUMERIC(14,2);
