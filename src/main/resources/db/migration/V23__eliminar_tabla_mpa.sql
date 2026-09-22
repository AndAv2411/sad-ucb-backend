-- La tabla mpa quedó sin uso el 2026-09-16: el estado del MPA (bloqueado/desbloqueado) se deriva
-- ahora de fase.estado (PREPARADO o APROBADO), no de una fila propia — ver MpaService. Su entidad y
-- su repositorio ya se habían borrado; esta migración borra lo que quedaba, el esquema.
--
-- Por qué es seguro: ninguna clase del backend la mapea (confirmado con un grep de @Table("mpa") en
-- todo src/main/java) y las 6 filas que tenía no aportan nada que fase.estado no reconstruya —
-- bloqueado = fase.estado IN ('PREPARADO', 'APROBADO'). No hace falta copiar nada a otro lado antes
-- de borrar.
--
-- Migración aditiva en el sentido de la convención del proyecto (no toca V1__baseline.sql), aunque
-- el efecto sea un DROP: el baseline sigue siendo la fuente de verdad verbatim de lo que existió al
-- principio, y esta es la migración que registra el cambio, no una edición retroactiva de aquella.

DROP TABLE mpa;
