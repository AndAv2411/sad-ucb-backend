-- Catálogo de ciclos de auditoría por proyecto (compras, ventas, nómina, etc.), para emparejar
-- cuestionarios de control interno (3.1) y flujogramas (3.2) del mismo ciclo, sin obligar a que
-- ambos existan. evidencia.ciclo_id es opcional y ON DELETE SET NULL: borrar un ciclo no borra
-- evidencia, solo la desetiqueta.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

CREATE TABLE ciclo_auditoria (
    id          BIGSERIAL PRIMARY KEY,
    proyecto_id BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    nombre      VARCHAR(150) NOT NULL,
    descripcion TEXT,
    creado_en   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (proyecto_id, nombre)
);
CREATE INDEX idx_ciclo_auditoria_proyecto ON ciclo_auditoria(proyecto_id);

ALTER TABLE evidencia ADD COLUMN ciclo_id BIGINT REFERENCES ciclo_auditoria(id) ON DELETE SET NULL;
CREATE INDEX idx_evidencia_ciclo ON evidencia(ciclo_id);
