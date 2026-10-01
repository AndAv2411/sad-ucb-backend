-- Estado "En proceso" de una sub-fase (pedido del autor, 2026-09-30).
--
-- Hasta acá una sub-fase pasaba de "Por iniciar" (NULL) a "Preparado" sin nada en el medio: con el formulario a medio
-- llenar y guardado seguía diciendo "Por iniciar". Ahora el primer guardado de contenido la pasa a EN_PROCESO
-- (FaseService.registrarEdicion), y retirar de revisión una sin observación vuelve ahí y no a "Por iniciar".

ALTER TABLE fase DROP CONSTRAINT fase_estado_check;
ALTER TABLE fase ADD CONSTRAINT fase_estado_check
    CHECK (estado IN ('EN_PROCESO', 'PREPARADO', 'REVISADO', 'APROBADO', 'OBSERVADO'));

-- Las que ya tienen algo guardado no están "por iniciar". Contenido = una fila en cualquiera de las tablas que cuelgan
-- de la sub-fase (las lecturas no crean filas: los GET devuelven el formulario vacío sin guardarlo) o un archivo vigente.
-- No se escribe historial: no se sabe quién la empezó, y el historial solo registra lo que alguien hizo.
UPDATE fase f
SET estado = 'EN_PROCESO'
WHERE f.estado IS NULL
  AND (
       EXISTS (SELECT 1 FROM entorno_externo x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM naturaleza_entidad x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM alcance_objetivo x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM tiempo_recurso x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM materialidad x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM riesgo x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM muestreo x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM procedimiento_auditoria x WHERE x.fase_id = f.id)
    OR EXISTS (SELECT 1 FROM evidencia x WHERE x.fase_id = f.id AND x.eliminado_en IS NULL)
  );

-- El estado del proyecto se deriva de los de sus sub-fases (FaseService.recalcularEstadoProyecto): uno que no tenía
-- ninguna empezada y ahora sí, deja de estar "por iniciar".
UPDATE proyecto p
SET estado = 'EN_PROCESO'
WHERE p.estado = 'POR_INICIAR'
  AND EXISTS (SELECT 1 FROM fase f WHERE f.proyecto_id = p.id AND f.estado IS NOT NULL);
