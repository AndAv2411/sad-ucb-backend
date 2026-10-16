-- P6 de la presentación del 2026-10-13: archivos en los hallazgos. Se sube uno nuevo (una evidencia con contexto
-- 'hallazgo', sin sub-fase) o se vincula uno ya subido en cualquier sub-fase del proyecto, que sigue siendo de su
-- sub-fase. El vínculo apunta a la versión que se eligió; al leer se muestra la vigente de su cadena (V38). Las reglas
-- están en HallazgoArchivoService.
ALTER TABLE evidencia DROP CONSTRAINT evidencia_contexto_check;
ALTER TABLE evidencia ADD CONSTRAINT evidencia_contexto_check CHECK (contexto IN (
    'cuestionario_ci', 'flujograma', 'analisis_riesgo', 'estados_financieros', 'poblacion_muestreo', 'mpa_borrador',
    'mpa_final', 'programa_auditoria', 'otro', 'materialidad', 'hallazgo'));

CREATE TABLE hallazgo_evidencia (
    hallazgo_id   BIGINT      NOT NULL REFERENCES hallazgo (id) ON DELETE CASCADE,
    evidencia_id  BIGINT      NOT NULL REFERENCES evidencia (id) ON DELETE CASCADE,
    vinculado_por BIGINT      NOT NULL REFERENCES usuario (id),
    vinculado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (hallazgo_id, evidencia_id)
);
CREATE INDEX idx_hallazgo_evidencia_evidencia ON hallazgo_evidencia (evidencia_id);
