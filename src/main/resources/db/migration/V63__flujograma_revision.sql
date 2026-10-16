-- P8 de la presentación del 2026-10-13: el flujograma de cada ciclo de la 3.2 se aprueba o se rechaza, como las
-- preguntas de la 3.1. Una fila por ciclo con la última decisión y **los archivos que se vieron al tomarla**
-- (evidencia_ids, ordenados): si los flujogramas vigentes del ciclo ya no son esos —se subió otro, una versión nueva,
-- se guardó desde el editor o se borró uno—, el ciclo vuelve a estar pendiente sin que nadie tenga que reiniciarlo.
-- Sin fila, pendiente. Las reglas están en FlujogramaRevisionService y FirmasDelFlujograma.
CREATE TABLE flujograma_revision (
    id            BIGSERIAL PRIMARY KEY,
    fase_id       BIGINT       NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    ciclo_id      BIGINT       NOT NULL REFERENCES ciclo_auditoria (id) ON DELETE CASCADE,
    estado        VARCHAR(10)  NOT NULL CHECK (estado IN ('APROBADO', 'RECHAZADO')),
    motivo        TEXT,
    evidencia_ids JSONB        NOT NULL,
    revisado_por  BIGINT       NOT NULL REFERENCES usuario (id),
    revisado_en   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_flujograma_revision UNIQUE (fase_id, ciclo_id),
    CONSTRAINT ck_flujograma_rechazo_con_motivo CHECK (estado <> 'RECHAZADO' OR motivo IS NOT NULL)
);

-- Las 3.2 ya revisadas o aprobadas se revisaron con la regla de antes: sus flujogramas vigentes quedan aprobados por
-- quien firmó «Revisado» (la última vez), en ese momento. Sin esto figurarían pendientes dentro de una sub-fase firmada,
-- y una revisada no podría llegar a «Aprobado» (con el contenido bloqueado, nadie podría aprobar el ciclo).
INSERT INTO flujograma_revision (fase_id, ciclo_id, estado, evidencia_ids, revisado_por, revisado_en)
SELECT f.id,
       e.ciclo_id,
       'APROBADO',
       jsonb_agg(e.id ORDER BY e.id),
       firma.usuario_id,
       firma.creado_en
FROM fase f
JOIN evidencia e
  ON e.fase_id = f.id
 AND e.contexto = 'flujograma'
 AND e.ciclo_id IS NOT NULL
 AND e.reemplazada_en IS NULL
 AND e.eliminado_en IS NULL
JOIN LATERAL (
    SELECT h.usuario_id, h.creado_en
    FROM fase_historial h
    WHERE h.fase_id = f.id
    ORDER BY (h.estado_nuevo = 'REVISADO') DESC, h.creado_en DESC, h.id DESC
    LIMIT 1
) firma ON TRUE
WHERE f.codigo = '3.2'
  AND f.estado IN ('REVISADO', 'APROBADO')
GROUP BY f.id, e.ciclo_id, firma.usuario_id, firma.creado_en;
