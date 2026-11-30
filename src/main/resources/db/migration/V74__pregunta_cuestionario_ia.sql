-- La IA sugiere preguntas para el cuestionario de control interno de la 3.1 (pedido del Dr. Mendoza, 2026-11-29). Lo
-- aceptado guarda su procedencia como los asuntos clave (V56): la marca, la justificación de quien la agregó y la fuente
-- del fragmento que la inspiró. Las tres se fijan al crear y no cambian al editar. La pregunta entra PENDIENTE, como
-- cualquier otra: la aprueba o la rechaza un revisor.
ALTER TABLE cuestionario_pregunta ADD COLUMN sugerido_por_ia BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE cuestionario_pregunta ADD COLUMN sin_respaldo_normativo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE cuestionario_pregunta ADD COLUMN justificacion_aceptacion TEXT;
ALTER TABLE cuestionario_pregunta ADD COLUMN fuente VARCHAR(200);

-- El registro de consultas a la IA admite las preguntas de control. Se repiten los valores de V56.
ALTER TABLE rag_consulta_log DROP CONSTRAINT rag_consulta_log_tipo_consulta_check;
ALTER TABLE rag_consulta_log ADD CONSTRAINT rag_consulta_log_tipo_consulta_check
    CHECK (tipo_consulta IN ('SUGERENCIA_RIESGO', 'CANDIDATO_MUESTREO', 'SUGERENCIA_PROCEDIMIENTO',
                             'SUGERENCIA_ASUNTO_CLAVE', 'SUGERENCIA_PREGUNTA_CONTROL'));
