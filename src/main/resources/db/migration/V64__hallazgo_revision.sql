-- P5 de la presentación del 2026-10-13: los hallazgos se aceptan o se rechazan, como las preguntas de la 3.1, y los
-- rechazados quedan como registro (no se editan ni se borran; un revisor puede aceptarlo después). Los que ya existían
-- nunca se revisaron: quedan pendientes. actualizado_en es la versión del bloqueo optimista.
ALTER TABLE hallazgo
    ADD COLUMN estado         VARCHAR(10) NOT NULL DEFAULT 'PENDIENTE'
        CONSTRAINT ck_hallazgo_estado CHECK (estado IN ('PENDIENTE', 'ACEPTADO', 'RECHAZADO')),
    ADD COLUMN motivo_rechazo TEXT,
    ADD COLUMN revisado_por   BIGINT REFERENCES usuario (id),
    ADD COLUMN revisado_en    TIMESTAMPTZ,
    ADD COLUMN actualizado_en TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD CONSTRAINT ck_hallazgo_rechazo_con_motivo CHECK (estado <> 'RECHAZADO' OR motivo_rechazo IS NOT NULL);

-- La versión de los que ya estaban: su fecha de creación, para que no cambie si la migración se aplica más tarde.
UPDATE hallazgo SET actualizado_en = creado_en;
