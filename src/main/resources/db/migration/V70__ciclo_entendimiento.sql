-- Revisión de AuditBrain del 2026-11-07 (lote 1), NIA 315: el entendimiento de cada ciclo en la 3.2, junto a su
-- flujograma: la narrativa del proceso y la prueba de recorrido. Van en el ciclo (uno por proyecto, como la 3.2) y no
-- en una tabla aparte. entendimiento_actualizado_en es su versión para el bloqueo optimista; null mientras no se
-- escribió nada. Cambiar los textos devuelve a pendiente la revisión del flujograma del ciclo (eso lo hace el servicio).
ALTER TABLE ciclo_auditoria
    ADD COLUMN narrativa_proceso            TEXT,
    ADD COLUMN prueba_recorrido             TEXT,
    ADD COLUMN entendimiento_actualizado_en TIMESTAMPTZ;
