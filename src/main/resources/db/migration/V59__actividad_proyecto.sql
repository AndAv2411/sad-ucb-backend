-- La bitácora de cada proyecto (pedido del autor, 2026-10-09): lo que pasó en el proyecto, a la vista de su equipo.
--
-- Es aparte de auditoria_log, la bitácora del sistema que solo ve el administrador: esa registra la seguridad y la
-- administración; esta, el trabajo del equipo (firmas, preguntas de la 3.1, archivos, ciclos, equipo, IA aceptada,
-- muestreo, hallazgos). Las preguntas de la 3.1 quedan solo acá.
--
-- detalle: datos legibles copiados en el momento (el texto de la pregunta, el ciclo, el nombre del archivo), para que
-- la entrada se siga leyendo aunque después se renombre o se borre lo que describe.
-- reconstruida: la fila se armó en esta migración con lo que la base ya guardaba, no se registró en el momento.

CREATE TABLE actividad_proyecto (
    id           BIGSERIAL PRIMARY KEY,
    proyecto_id  BIGINT      NOT NULL REFERENCES proyecto (id) ON DELETE CASCADE,
    fase_id      BIGINT      REFERENCES fase (id) ON DELETE SET NULL,
    usuario_id   BIGINT      REFERENCES usuario (id) ON DELETE SET NULL,
    tipo         VARCHAR(60) NOT NULL,
    detalle      JSONB       NOT NULL DEFAULT '{}'::jsonb,
    reconstruida BOOLEAN     NOT NULL DEFAULT false,
    creado_en    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_actividad_proyecto ON actividad_proyecto (proyecto_id, id DESC);

-- Lo anterior se reconstruye con lo que tiene autor y fecha. Un solo INSERT ordenado por fecha: así los id siguen al
-- tiempo y «lo más nuevo primero» (por id) es cierto también para lo reconstruido. Riesgos, procedimientos, ciclos y
-- muestreos no guardan quién los hizo: no se reconstruyen.
INSERT INTO actividad_proyecto (proyecto_id, fase_id, usuario_id, tipo, detalle, reconstruida, creado_en)
SELECT proyecto_id, fase_id, usuario_id, tipo, detalle, true, creado_en
FROM (
    -- Firmas y el primer guardado, del historial de cada sub-fase. El orden de los WHEN importa: retirar puede
    -- terminar en OBSERVADO, EN_PROCESO o NULL, y deshacer la revisión es REVISADO → PREPARADO con retirada.
    SELECT f.proyecto_id, h.fase_id, h.usuario_id,
           CASE
               WHEN h.retirada AND h.estado_anterior = 'REVISADO' THEN 'REVISION_DESHECHA'
               WHEN h.retirada THEN 'FASE_RETIRADA'
               WHEN h.estado_nuevo = 'EN_PROCESO' AND h.estado_anterior IS NULL THEN 'FASE_INICIADA'
               WHEN h.estado_nuevo = 'PREPARADO' THEN 'FASE_PREPARADA'
               WHEN h.estado_nuevo = 'REVISADO' THEN 'FASE_REVISADA'
               WHEN h.estado_nuevo = 'APROBADO' THEN 'FASE_APROBADA'
               WHEN h.estado_nuevo = 'OBSERVADO' THEN 'FASE_OBSERVADA'
           END AS tipo,
           CASE WHEN h.estado_nuevo = 'OBSERVADO' AND NOT h.retirada
                THEN jsonb_build_object('comentario', left(h.comentario, 300)) ELSE '{}'::jsonb END AS detalle,
           h.creado_en
    FROM fase_historial h JOIN fase f ON f.id = h.fase_id
    UNION ALL
    SELECT p.id, NULL, p.creado_por, 'PROYECTO_CREADO', jsonb_build_object('nombre', p.nombre), p.creado_en
    FROM proyecto p
    UNION ALL
    -- Las preguntas de la 3.1: quién la escribió (o la trajo del banco) y su revisión vigente.
    SELECT f.proyecto_id, q.fase_id, q.creado_por, 'PREGUNTA_ESCRITA',
           jsonb_strip_nulls(jsonb_build_object('texto', left(q.texto, 300), 'ciclo', c.nombre,
                                                'delBanco', CASE WHEN q.banco_pregunta_id IS NOT NULL THEN true END)),
           q.creado_en
    FROM cuestionario_pregunta q JOIN fase f ON f.id = q.fase_id LEFT JOIN ciclo_auditoria c ON c.id = q.ciclo_id
    UNION ALL
    SELECT f.proyecto_id, q.fase_id, q.revisado_por,
           CASE q.estado WHEN 'APROBADA' THEN 'PREGUNTA_APROBADA' ELSE 'PREGUNTA_RECHAZADA' END,
           jsonb_strip_nulls(jsonb_build_object('texto', left(q.texto, 300), 'ciclo', c.nombre,
                                                'motivo', left(q.motivo_rechazo, 300))),
           q.revisado_en
    FROM cuestionario_pregunta q JOIN fase f ON f.id = q.fase_id LEFT JOIN ciclo_auditoria c ON c.id = q.ciclo_id
    WHERE q.estado IN ('APROBADA', 'RECHAZADA') AND q.revisado_por IS NOT NULL AND q.revisado_en IS NOT NULL
    UNION ALL
    -- Los archivos: cada versión subida y los borrados.
    SELECT e.proyecto_id, e.fase_id, e.subido_por,
           CASE WHEN e.version > 1 THEN 'ARCHIVO_NUEVA_VERSION' ELSE 'ARCHIVO_SUBIDO' END,
           jsonb_strip_nulls(jsonb_build_object('nombre', e.nombre_archivo, 'ciclo', c.nombre,
                                                'version', CASE WHEN e.version > 1 THEN e.version END)),
           e.subido_en
    FROM evidencia e LEFT JOIN ciclo_auditoria c ON c.id = e.ciclo_id
    UNION ALL
    SELECT e.proyecto_id, e.fase_id, e.eliminado_por, 'ARCHIVO_BORRADO',
           jsonb_strip_nulls(jsonb_build_object('nombre', e.nombre_archivo, 'ciclo', c.nombre)),
           e.eliminado_en
    FROM evidencia e LEFT JOIN ciclo_auditoria c ON c.id = e.ciclo_id
    WHERE e.eliminado_en IS NOT NULL AND e.eliminado_por IS NOT NULL
    UNION ALL
    SELECT h.proyecto_id, NULL, h.creado_por, 'HALLAZGO_CREADO',
           jsonb_build_object('condicion', left(h.condicion, 160)), h.creado_en
    FROM hallazgo h
    UNION ALL
    -- Las invitaciones: el nombre del invitado, no su correo.
    SELECT i.proyecto_id, NULL, i.invitado_por, 'INVITACION_ENVIADA',
           jsonb_build_object('nombre', u.nombre, 'rol', i.rol_propuesto), i.creado_en
    FROM invitacion_proyecto i JOIN usuario u ON u.id = i.usuario_invitado_id
    UNION ALL
    SELECT i.proyecto_id, NULL, i.usuario_invitado_id,
           CASE i.estado WHEN 'ACEPTADA' THEN 'INVITACION_ACEPTADA' ELSE 'INVITACION_RECHAZADA' END,
           jsonb_build_object('rol', i.rol_propuesto), i.respondido_en
    FROM invitacion_proyecto i
    WHERE i.estado IN ('ACEPTADA', 'RECHAZADA') AND i.respondido_en IS NOT NULL
) AS anterior
WHERE tipo IS NOT NULL
ORDER BY creado_en;
