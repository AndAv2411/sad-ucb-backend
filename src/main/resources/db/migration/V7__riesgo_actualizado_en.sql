-- riesgo era el único módulo de contenido editable sin @Version: dos ediciones concurrentes se
-- pisaban en silencio. Se agrega actualizado_en como columna de versión, mismo patrón que
-- materialidad y el resto de las entidades de contenido.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE riesgo ADD COLUMN actualizado_en TIMESTAMPTZ NOT NULL DEFAULT now();
