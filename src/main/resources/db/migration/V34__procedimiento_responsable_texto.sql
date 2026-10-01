-- El responsable de un procedimiento de 5.1 pasa de "un usuario del sistema" a texto (2026-09-29).
--
-- Pedido del autor: el programa asigna tareas al EQUIPO DEL ENCARGO de 2.1 —el que figura en la sección 3 del MPA—,
-- que puede incluir gente sin cuenta en el sistema. Los miembros del proyecto siguen disponibles en la pantalla como
-- segunda opción.
--
-- Texto y no una referencia a equipo_encargo: al guardar 2.1 el backend borra el equipo y lo vuelve a insertar
-- (AlcanceObjetivoService), así que los ids cambian en cada guardado y una FK se perdería cada vez. Se guarda
-- "Nombre · Cargo", tal como se eligió.

ALTER TABLE procedimiento_auditoria ADD COLUMN responsable VARCHAR(260);

-- Lo ya asignado no se pierde: pasa el nombre del usuario.
UPDATE procedimiento_auditoria p
SET responsable = u.nombre
FROM usuario u
WHERE p.responsable_id = u.id;

ALTER TABLE procedimiento_auditoria DROP COLUMN responsable_id;
