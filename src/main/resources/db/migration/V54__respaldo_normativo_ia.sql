-- La IA sin base de conocimientos y el modelo de embeddings de cada fragmento (2026-10-08).
--
-- 1. Desde ahora la IA sugiere también sin documentos en el diccionario (o sin fragmentos que tengan que ver), con
--    los datos del proyecto y sin citar normas. Lo que se acepta así queda marcado: el docente tiene que poder
--    distinguir un riesgo o un procedimiento que la IA apoyó en una norma de la base de uno que no (decisión del
--    autor). Es procedencia, como sugerido_por_ia: se fija al crear y no cambia al editar. Las filas anteriores
--    quedan en FALSE: una referencia vacía en una fila vieja puede ser una edición del estudiante, y deducir la
--    marca sería adivinar.
ALTER TABLE riesgo ADD COLUMN sin_respaldo_normativo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE procedimiento_auditoria ADD COLUMN sin_respaldo_normativo BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. El modelo de embeddings que hizo cada vector. Vectores de modelos distintos no se comparan, aunque tengan la
--    misma dimensión: si al desplegar se cambiara de modelo, la búsqueda devolvería cualquier cosa sin ningún
--    error. El servicio de IA busca y cuenta solo los del modelo actual; los demás (y los NULL, de un modelo que no
--    se sabe) cuentan como desactualizados hasta que se reindexen. Hasta hoy se usó siempre el mismo modelo (está
--    en la configuración del servicio desde su primer commit), así que los existentes se marcan con ese.
ALTER TABLE nia_fragmento ADD COLUMN modelo_embedding VARCHAR(200);
UPDATE nia_fragmento SET modelo_embedding = 'sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2';
