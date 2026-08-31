-- diccionario_documento era la única tabla de archivos sin columna de MIME (a diferencia de
-- evidencia.tipo_mime) — el MIME real se adivinaba de la extensión del nombre del archivo,
-- con una tabla hardcodeada que hay que mantener a mano. Ahora se guarda el MIME real que
-- manda el navegador al subir, igual que evidencia.
--
-- Nullable, sin backfill: las filas ya existentes (y las de categoría VIDEO, que no tienen
-- archivo) quedan en NULL — el servicio mantiene el fallback por extensión para esos casos.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE diccionario_documento ADD COLUMN tipo_mime VARCHAR(100);
