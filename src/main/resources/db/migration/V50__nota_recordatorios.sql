-- Recordatorios de la fecha límite de las notas (B5, pedido del autor del 2026-10-06): un aviso a la campana de quien
-- recibe la nota un día antes de que venza, y otro el mismo día. Para todas las notas abiertas con fecha, personales o
-- no.
--
-- No hay tareas programadas (en Cloud Run el trabajo en segundo plano se queda sin CPU, decisión del 2026-09-11): los
-- recordatorios se generan cuando la persona abre la aplicación (`GET /dashboard`, que la campana pide siempre). Estas
-- columnas dicen cuál ya se mandó, para no repetirlo; cambiar la fecha límite las vuelve a NULL.

ALTER TABLE nota_subfase
    ADD COLUMN recordada_antes_en TIMESTAMPTZ,
    ADD COLUMN recordada_dia_en   TIMESTAMPTZ;
