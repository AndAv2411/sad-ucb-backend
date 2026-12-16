-- Sugerencia del tribunal en la defensa (2026-12-10), que el Dr. Mendoza respaldó: que el estudiante explique por qué
-- eligió ese tamaño de muestra antes de sortear, y que queden todos los sorteos para que el docente, como revisor, los
-- vea.
--
-- La justificación ya existía (`muestreo.justificacion`, NIA 230) pero era opcional: desde ahora «Sortear» la exige
-- (lo valida el servicio, no la base, para que los muestreos que ya tienen sorteo sigan siendo válidos).
--
-- El historial: hasta ahora, cada «Sortear» reemplazaba la muestra anterior y cada sorteo de prueba reemplazaba al
-- anterior (V47), así que el revisor no podía saber cuántas veces se sorteó ni con qué semillas: un estudiante podía
-- probar semillas hasta dar con la muestra que le convenía. Cada sorteo, válido o de prueba, deja aquí una fila que no
-- se borra al volver a sortear, al cambiar un parámetro ni al reimportar la población; solo se va con el muestreo.
--
-- Va en su propia tabla, aparte de `muestreo_elemento` y `muestreo_prueba`, por la misma razón que V47: nada de lo que
-- lee la muestra vigente (el resultado, el Excel, el contexto de la IA) puede mezclarse con el historial.
--
-- Los parámetros se copian tal como estaban al sortear (tamaño, semilla, rango, duplicados, partidas específicas y la
-- justificación): después pueden cambiar en el muestreo. `posiciones`: los números de registro sorteados, como en V47.

CREATE TABLE muestreo_sorteo (
    id                    BIGSERIAL   PRIMARY KEY,
    muestreo_id           BIGINT      NOT NULL REFERENCES muestreo (id) ON DELETE CASCADE,
    tipo                  VARCHAR(20) NOT NULL CHECK (tipo IN ('MUESTRA', 'PRUEBA')),
    semilla               BIGINT      NOT NULL,
    tamano_muestra        INT         NOT NULL,
    registro_desde        INT         NOT NULL,
    registro_hasta        INT         NOT NULL,
    permitir_duplicados   BOOLEAN     NOT NULL,
    partidas_especificas  INT         NOT NULL,
    registros_poblacion   INT         NOT NULL,
    posiciones            JSONB       NOT NULL,
    justificacion         TEXT,
    usuario_id            BIGINT      REFERENCES usuario (id),
    ejecutado_en          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_muestreo_sorteo_muestreo ON muestreo_sorteo (muestreo_id, ejecutado_en DESC);
