-- Observaciones de auditoría tras la presentación del 2026-09-30. Tres cambios de modelo, independientes entre sí.

-- 1. El riesgo se clasifica por CICLO del proyecto (los de cuestionarios y flujogramas), no por una categoría de
--    texto libre: así la matriz de 4.3 y su mapa de calor se leen por ciclo.
ALTER TABLE riesgo ADD COLUMN ciclo_id BIGINT REFERENCES ciclo_auditoria(id) ON DELETE SET NULL;
CREATE INDEX idx_riesgo_ciclo ON riesgo(ciclo_id);

-- Las categorías ya escritas no se pierden: la que no coincide con un ciclo del proyecto (sin mirar mayúsculas)
-- pasa a ser un ciclo nuevo de ese proyecto.
INSERT INTO ciclo_auditoria (proyecto_id, nombre)
SELECT DISTINCT ON (f.proyecto_id, lower(btrim(r.categoria))) f.proyecto_id, btrim(r.categoria)
FROM riesgo r
JOIN fase f ON f.id = r.fase_id
WHERE btrim(coalesce(r.categoria, '')) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM ciclo_auditoria c
      WHERE c.proyecto_id = f.proyecto_id AND lower(c.nombre) = lower(btrim(r.categoria)))
ORDER BY f.proyecto_id, lower(btrim(r.categoria)), r.id;

UPDATE riesgo r
SET ciclo_id = (
    SELECT min(c.id) FROM ciclo_auditoria c
    JOIN fase f ON f.proyecto_id = c.proyecto_id
    WHERE f.id = r.fase_id AND lower(c.nombre) = lower(btrim(r.categoria)))
WHERE btrim(coalesce(r.categoria, '')) <> '';

ALTER TABLE riesgo DROP COLUMN categoria;

-- 2. Un procedimiento del programa puede probar más de una aserción.
CREATE TABLE procedimiento_asercion (
    procedimiento_id    BIGINT NOT NULL REFERENCES procedimiento_auditoria(id) ON DELETE CASCADE,
    asercion            VARCHAR(30) NOT NULL
                            CHECK (asercion IN ('EXISTENCIA', 'OCURRENCIA', 'INTEGRIDAD', 'EXACTITUD',
                                                'VALORACION', 'CORTE', 'CLASIFICACION',
                                                'DERECHOS_OBLIGACIONES', 'PRESENTACION')),
    PRIMARY KEY (procedimiento_id, asercion)
);

INSERT INTO procedimiento_asercion (procedimiento_id, asercion)
SELECT id, asercion FROM procedimiento_auditoria WHERE asercion IS NOT NULL;

ALTER TABLE procedimiento_auditoria DROP COLUMN asercion;

-- 3. "Resultado normalizado": un dato que escribe el auditor junto a cada materialidad (la global, la de desempeño
--    y cada específica). No entra en ningún cálculo.
ALTER TABLE materialidad ADD COLUMN resultado_normalizado NUMERIC(14, 2);
ALTER TABLE materialidad ADD COLUMN resultado_normalizado_desempeno NUMERIC(14, 2);
ALTER TABLE materialidad_especifica ADD COLUMN resultado_normalizado NUMERIC(16, 2);
