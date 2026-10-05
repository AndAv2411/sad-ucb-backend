-- El sorteo de prueba de un muestreo (B6 del Dr. Mendoza, 2026-10-05). Hay una semilla principal por muestreo: la del
-- intento válido, la que da la muestra que va al papel de trabajo (`muestreo.semilla` y `muestreo_elemento`). La de
-- prueba sirve para probar otra semilla —o la misma, para comprobar que el sorteo se reproduce— sin tocar la muestra:
-- se guarda, y la siguiente prueba la reemplaza (decisión del autor).
--
-- Va en su propia tabla, y no como una marca en `muestreo_elemento`, para que nada de lo que lee la muestra (el
-- resultado, el Excel, el contexto de la IA) pueda mezclar una prueba con la muestra por olvidarse un filtro. Tampoco
-- toca la fila del muestreo: su versión (bloqueo optimista) no cambia al probar.
--
-- `posiciones`: los números de registro sorteados, en el orden del resultado y con sus repeticiones si se permiten
-- duplicados. Las partidas específicas no se guardan: son las mismas que en la muestra.

CREATE TABLE muestreo_prueba (
    muestreo_id  BIGINT      PRIMARY KEY REFERENCES muestreo (id) ON DELETE CASCADE,
    semilla      BIGINT      NOT NULL,
    posiciones   JSONB       NOT NULL,
    ejecutado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);
