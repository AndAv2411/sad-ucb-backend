-- Qué columnas del Excel de la población son numéricas (2026-10-02, B6 del Dr. Mendoza: filtrar y ordenar la
-- población por columna). Una columna es numérica si tiene al menos un número y ningún texto, las celdas vacías no
-- cuentan. Con eso la pantalla ofrece, en cada columna, los filtros que tienen sentido: mayor, menor o igual en las
-- numéricas, y contiene, empieza con, es igual o no contiene en las de texto.
--
-- Desde ahora lo calcula la importación. Acá se completa para las poblaciones ya importadas con columnas (V42), con la
-- misma regla, mirando todos sus registros. Las anteriores a V42 no tienen columnas del Excel y quedan en NULL.

ALTER TABLE muestreo ADD COLUMN columnas_numericas_poblacion JSONB;

UPDATE muestreo m
SET columnas_numericas_poblacion = (
    SELECT jsonb_agg(
               EXISTS (SELECT 1
                       FROM poblacion_elemento p
                       WHERE p.muestreo_id = m.id
                         AND jsonb_typeof(p.datos -> i) = 'number')
               AND NOT EXISTS (SELECT 1
                               FROM poblacion_elemento p
                               WHERE p.muestreo_id = m.id
                                 AND jsonb_typeof(p.datos -> i) NOT IN ('number', 'null'))
               ORDER BY i)
    FROM generate_series(0, jsonb_array_length(m.columnas_poblacion) - 1) AS i
)
WHERE m.columnas_poblacion IS NOT NULL
  AND jsonb_array_length(m.columnas_poblacion) > 0;
