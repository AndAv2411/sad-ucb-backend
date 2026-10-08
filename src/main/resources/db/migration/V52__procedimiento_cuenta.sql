-- Ciclo o cuenta en el programa de auditoría de la 5.3 (B7 del Dr. Mendoza, 2026-10-08).
--
-- Cada procedimiento va en un ciclo del proyecto o en una cuenta (texto libre), exactamente uno de los dos (decisión
-- del autor, consultada con los docentes). La base solo impide los dos a la vez: «ninguno» tiene que poder existir,
-- porque los procedimientos anteriores a esta migración pueden no tener ciclo y porque borrar un ciclo deja los suyos
-- en NULL (ON DELETE SET NULL, V33). Que haya uno lo exige el backend al crear y al editar, y la pantalla los muestra
-- aparte («Sin ciclo ni cuenta») para que alguien les asigne uno.

ALTER TABLE procedimiento_auditoria ADD COLUMN cuenta VARCHAR(200);

ALTER TABLE procedimiento_auditoria ADD CONSTRAINT procedimiento_ciclo_o_cuenta
    CHECK (ciclo_id IS NULL OR cuenta IS NULL);

-- Los que responden a un riesgo con ciclo y no tienen uno propio pasan al ciclo de su riesgo: es lo que la pantalla ya
-- proponía al elegir el riesgo, y deja menos procedimientos por reasignar a mano.
UPDATE procedimiento_auditoria p
SET ciclo_id = r.ciclo_id
FROM riesgo r
WHERE p.riesgo_id = r.id
  AND p.ciclo_id IS NULL
  AND r.ciclo_id IS NOT NULL;
