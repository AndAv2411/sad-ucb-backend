-- Dos cambios de evidencia pedidos por el usuario el 2026-09-22.
--
-- 1. Una descripción opcional para cualquier archivo subido, en todas las sub-fases: con solo el
--    nombre del archivo, quien revisa no sabe qué es "Documento1.pdf" sin descargarlo. VARCHAR(500)
--    y no TEXT: es una línea de contexto, no un relato. El @Size del controlador dice lo mismo.
--
-- 2. La sub-fase 1.2 deja de tener su bloque propio de "Análisis de riesgo": lo que se adjunte ahí
--    va a los documentos de respaldo genéricos ('otro'), como en cualquier otra sub-fase. Los
--    archivos que ya estaban subidos como 'analisis_riesgo' en 1.2 se pasan a 'otro', o quedarían
--    invisibles (la pantalla ya no los pide). De paso deja de colarse en el anexo "Mapa de calor de
--    riesgos" del borrador del MPA, que lista todo 'analisis_riesgo' del proyecto y que en
--    realidad le corresponde solo a lo subido en 4.3.
--
-- 'analisis_riesgo' sigue siendo un valor válido del CHECK: lo usa 4.3.

ALTER TABLE evidencia ADD COLUMN descripcion VARCHAR(500);

UPDATE evidencia
SET contexto = 'otro'
WHERE contexto = 'analisis_riesgo'
  AND fase_id IN (SELECT id FROM fase WHERE codigo = '1.2');
