-- Revisión de AuditBrain del 2026-11-07 (lote 2; NIA 220 y código de ética): cada miembro declara su independencia
-- respecto de la entidad auditada en su propio proyecto. independencia_declarada_en en null es «pendiente»; la
-- situación, si la informó. No condiciona ninguna firma: los miembros que ya existían quedan pendientes.
ALTER TABLE proyecto_miembro
    ADD COLUMN independencia_declarada_en TIMESTAMPTZ,
    ADD COLUMN independencia_situacion    TEXT;
