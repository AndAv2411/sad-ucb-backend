-- Retirar una sub-fase de revisión (pedido del usuario, 2026-09-22): el operativo que la marcó
-- preparada por error la devuelve al estado que tenía, sin necesitar que un revisor la observe.
--
-- 1. estado_nuevo deja de ser NOT NULL. Retirar una sub-fase que nunca se observó la devuelve a
--    "Por iniciar", que en fase.estado es NULL desde el baseline (el enum de 3 valores, HANDOFF.md
--    §9 fila 2). Sin esto, esa transición no se podría registrar en el historial.
--
-- 2. retirada distingue el retiro de una revisión. Retirar una sub-fase que estaba observada deja
--    PREPARADO → OBSERVADO, exactamente la misma fila que escribe un revisor al observar: sin la
--    marca, el historial diría que alguien la revisó cuando nadie lo hizo. Las filas existentes son
--    todas transiciones normales, así que el DEFAULT false es correcto para ellas.

ALTER TABLE fase_historial ALTER COLUMN estado_nuevo DROP NOT NULL;

ALTER TABLE fase_historial ADD COLUMN retirada BOOLEAN NOT NULL DEFAULT false;
