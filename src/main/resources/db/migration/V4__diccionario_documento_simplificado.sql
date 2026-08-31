-- La categoría original (PLANTILLA/NORMATIVA/VIDEO) clasificaba por contenido. Se simplifica a solo
-- DOCUMENTO/VIDEO (tipo de render en el frontend: archivo descargable vs. reproductor de video), para
-- no tener que agregar una categoría nueva cada vez que aparezca un tipo de documento distinto.
-- La nomenclatura específica de cada documento (plantilla, norma, guía...) va en la nueva columna
-- 'descripcion' en vez de en la categoría. El módulo todavía no está implementado, no hay datos que migrar.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE diccionario_documento DROP CONSTRAINT diccionario_documento_categoria_check;

ALTER TABLE diccionario_documento ADD CONSTRAINT diccionario_documento_categoria_check
    CHECK (categoria IN ('DOCUMENTO', 'VIDEO'));

ALTER TABLE diccionario_documento ADD COLUMN descripcion TEXT;
