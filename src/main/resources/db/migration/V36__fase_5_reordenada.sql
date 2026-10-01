-- Observación de auditoría tras la presentación del 2026-09-30: la fase 5 queda en tres sub-fases y en otro orden.
--
--   5.1  Asuntos clave de auditoría                              (nueva; todavía sin formulario propio)
--   5.2  Memorando de Planificación de Auditoría General (MPA)   (la 5.2 de siempre, con otro nombre)
--   5.3  Planificación detallada                                 (lo que era la 5.1, «Programas de auditoría»)
--
-- El proyecto pasa de 11 a 12 sub-fases. Los procedimientos, evidencias, historial y notificaciones cuelgan del id
-- de la fase, no de su código, así que se mueven solos con ella.

-- 1. El programa de auditoría deja el código 5.1 y pasa al final. Va primero: (proyecto_id, codigo) es único.
UPDATE fase SET codigo = '5.3', nombre = 'Planificación detallada', orden = 12 WHERE codigo = '5.1';

-- 2. El MPA conserva código y orden; solo cambia el nombre.
UPDATE fase SET nombre = 'Memorando de Planificación de Auditoría General (MPA)' WHERE codigo = '5.2';

-- 3. La sub-fase nueva, en «Por iniciar», para todos los proyectos que ya existen.
INSERT INTO fase (proyecto_id, fase_padre, codigo, nombre, orden)
SELECT id, 5, '5.1', 'Asuntos clave de auditoría', 10 FROM proyecto;

-- 4. Un proyecto que estaba TERMINADO (todas aprobadas) ya no lo está: le falta la sub-fase nueva. Queda EN_PROCESO,
--    que es lo que daría FaseService.recalcularEstadoProyecto con once aprobadas y una sin empezar.
UPDATE proyecto SET estado = 'EN_PROCESO' WHERE estado = 'TERMINADO';
