-- La IA sugiere asuntos clave en la 5.1 (B7c del Dr. Mendoza, 2026-10-08): punto 3 del candado pedagógico. Lo
-- aceptado guarda su procedencia como los riesgos (V33) y los procedimientos (V33, V54): la marca, la justificación
-- de quien lo aceptó y si la sugerencia no traía una fuente de la base. Las tres se fijan al crear y no cambian al
-- editar. `fuente` es la del fragmento que respalda la sugerencia —una norma o el nombre de un documento del
-- diccionario (V55)—, y también se puede escribir a mano.
ALTER TABLE asunto_clave ADD COLUMN sugerido_por_ia BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE asunto_clave ADD COLUMN sin_respaldo_normativo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE asunto_clave ADD COLUMN justificacion_aceptacion TEXT;
ALTER TABLE asunto_clave ADD COLUMN fuente VARCHAR(200);

-- El registro de consultas a la IA admite el tercer punto. Se repiten los valores de V33.
ALTER TABLE rag_consulta_log DROP CONSTRAINT rag_consulta_log_tipo_consulta_check;
ALTER TABLE rag_consulta_log ADD CONSTRAINT rag_consulta_log_tipo_consulta_check
    CHECK (tipo_consulta IN ('SUGERENCIA_RIESGO', 'CANDIDATO_MUESTREO', 'SUGERENCIA_PROCEDIMIENTO',
                             'SUGERENCIA_ASUNTO_CLAVE'));
