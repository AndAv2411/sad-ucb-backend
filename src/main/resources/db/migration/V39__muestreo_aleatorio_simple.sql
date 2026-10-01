-- Observación de auditoría tras la presentación del 2026-09-30, confirmada después con el equipo de auditoría:
-- el muestreo de 4.2 pasa a ser ALEATORIO SIMPLE DE REGISTROS, como el "Random Record Sampling" de CaseWare IDEA.
--
--   * Sin cálculo detrás: el tamaño de la muestra lo escribe el auditor. Se retira el modelo de unidad monetaria
--     (riesgo, incorrección esperada, factor de confiabilidad, intervalo y arranque).
--   * Reproducible: con la misma población, el mismo tamaño, el mismo rango de registros, las mismas partidas
--     específicas y la misma SEMILLA, el sorteo da exactamente los mismos registros.
--   * Varios muestreos por sub-fase, uno por población (cuentas por cobrar, inventarios, …).
--   * No todos los registros tienen saldo: se importan igual y pueden salir en la muestra.
--   * Las partidas específicas se eligen antes y no vuelven a entrar al sorteo.

-- 1. Varios muestreos por sub-fase: fuera la unicidad por fase, y cada uno con su nombre.
ALTER TABLE muestreo DROP CONSTRAINT muestreo_fase_id_key;
CREATE INDEX idx_muestreo_fase ON muestreo(fase_id);
ALTER TABLE muestreo ADD COLUMN nombre VARCHAR(150);
UPDATE muestreo SET nombre = left(coalesce(nullif(btrim(cuenta_examinada), ''), poblacion_nombre, 'Muestreo 1'), 150);
ALTER TABLE muestreo ALTER COLUMN nombre SET NOT NULL;
ALTER TABLE muestreo ADD COLUMN creado_en TIMESTAMPTZ NOT NULL DEFAULT now();

-- 2. Fuera el modelo de unidad monetaria. La materialidad de ejecución se sigue usando, pero se lee de 4.1.
ALTER TABLE muestreo DROP COLUMN materialidad_ejecucion;
ALTER TABLE muestreo DROP COLUMN incorreccion_esperada;
ALTER TABLE muestreo DROP COLUMN riesgo_incorreccion_material;
ALTER TABLE muestreo DROP COLUMN otros_procedimientos_sustantivos;
ALTER TABLE muestreo DROP COLUMN arranque_aleatorio;

-- 3. Los parámetros del sorteo, los mismos que pide IDEA.
ALTER TABLE muestreo ADD COLUMN tamano_muestra INT CHECK (tamano_muestra > 0);
ALTER TABLE muestreo ADD COLUMN semilla BIGINT CHECK (semilla >= 0);
ALTER TABLE muestreo ADD COLUMN registro_desde INT CHECK (registro_desde > 0);
ALTER TABLE muestreo ADD COLUMN registro_hasta INT CHECK (registro_hasta > 0);
ALTER TABLE muestreo ADD COLUMN permitir_duplicados BOOLEAN NOT NULL DEFAULT false;
-- No nulo: hay un sorteo vigente para estos datos. Cambiar la población o un parámetro lo vuelve a null.
ALTER TABLE muestreo ADD COLUMN ejecutado_en TIMESTAMPTZ;

-- 4. El número de registro de IDEA: la posición en el orden en que se importó (1..N). Es lo que fija el rango y lo
--    que hace reproducible el sorteo. El n.º de fila / n.º del Excel sigue en numero_fila, para ubicar el registro.
ALTER TABLE poblacion_elemento ADD COLUMN posicion INT;
UPDATE poblacion_elemento p SET posicion = o.n
FROM (SELECT id, row_number() OVER (PARTITION BY muestreo_id ORDER BY numero_fila, id) AS n FROM poblacion_elemento) o
WHERE o.id = p.id;
ALTER TABLE poblacion_elemento ALTER COLUMN posicion SET NOT NULL;
CREATE UNIQUE INDEX uq_poblacion_elemento_posicion ON poblacion_elemento(muestreo_id, posicion);

-- 5. La muestra guarda también la posición y el código de cada registro.
ALTER TABLE muestreo_elemento ADD COLUMN posicion INT;
ALTER TABLE muestreo_elemento ADD COLUMN codigo VARCHAR(50);

-- Las muestras de antes eran de unidad monetaria y no tienen semilla: no se pueden reproducir con el método nuevo.
-- Se descartan; la población y las partidas específicas marcadas se conservan.
DELETE FROM muestreo_elemento;
