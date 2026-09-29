-- Programa de auditoría de la sub-fase 5.1 (Figura 35), 2026-09-28.
--
-- Hasta ahora 5.1 era solo una subida de archivos (evidencia PROGRAMA_AUDITORIA). El programa pasa a ser un
-- formulario: cada procedimiento responde a un riesgo evaluado en 4.3 (NIA 330), y sobre esa relación trabaja el
-- punto 2 de la IA, que propone procedimientos para los riesgos ya evaluados. La subida de archivos sigue.
--
-- Las tres referencias son opcionales y ON DELETE SET NULL: borrar un riesgo, un ciclo o una cuenta no borra el
-- trabajo del programa, solo lo deja sin ese vínculo para que alguien lo reasigne.

CREATE TABLE procedimiento_auditoria (
    id                          BIGSERIAL PRIMARY KEY,
    fase_id                     BIGINT NOT NULL REFERENCES fase(id) ON DELETE CASCADE,
    riesgo_id                   BIGINT REFERENCES riesgo(id) ON DELETE SET NULL,
    ciclo_id                    BIGINT REFERENCES ciclo_auditoria(id) ON DELETE SET NULL,
    procedimiento               TEXT NOT NULL,
    -- Las afirmaciones de la NIA 315 (Revisada), en las dos familias: transacciones y saldos.
    asercion                    VARCHAR(30)
                                    CHECK (asercion IN ('EXISTENCIA', 'OCURRENCIA', 'INTEGRIDAD', 'EXACTITUD',
                                                        'VALORACION', 'CORTE', 'CLASIFICACION',
                                                        'DERECHOS_OBLIGACIONES', 'PRESENTACION')),
    responsable_id              BIGINT REFERENCES usuario(id) ON DELETE SET NULL,
    -- La referencia al papel de trabajo donde se documenta ("C-1"), como en el mockup.
    referencia_papel_trabajo    VARCHAR(20),
    referencia_nia              VARCHAR(50),
    -- Procedencia, no aceptación: igual que riesgo.sugerido_por_ia (HANDOFF.md §7).
    sugerido_por_ia             BOOLEAN NOT NULL DEFAULT FALSE,
    -- Por qué el estudiante aceptó la sugerencia de la IA (ver el ALTER de riesgo, abajo).
    justificacion_aceptacion    TEXT,
    creado_en                   TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en              TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_procedimiento_auditoria_fase ON procedimiento_auditoria(fase_id);
CREATE INDEX idx_procedimiento_auditoria_riesgo ON procedimiento_auditoria(riesgo_id);

-- Justificación de la aceptación (pedido del usuario, 2026-09-28): quien acepta una sugerencia de la IA tiene que
-- decir por qué. Es el candado pedagógico llevado un paso más allá: aceptar deja de ser un clic y pasa a ser un
-- juicio escrito que el docente puede leer. Obligatoria al crear con sugerido_por_ia = TRUE (lo valida el backend,
-- no la base: las filas anteriores a esta migración no la tienen y no se inventa una).
ALTER TABLE riesgo ADD COLUMN justificacion_aceptacion TEXT;

-- El registro de consultas a la IA admite el segundo punto. CANDIDATO_MUESTREO queda: el punto 2 estuvo en el
-- muestreo hasta el 2026-09-24 y no se reescribe la historia de una base que pudo haberlo usado.
ALTER TABLE rag_consulta_log DROP CONSTRAINT rag_consulta_log_tipo_consulta_check;
ALTER TABLE rag_consulta_log ADD CONSTRAINT rag_consulta_log_tipo_consulta_check
    CHECK (tipo_consulta IN ('SUGERENCIA_RIESGO', 'CANDIDATO_MUESTREO', 'SUGERENCIA_PROCEDIMIENTO'));
