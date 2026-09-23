-- Borrado lógico de evidencias, y solo el autor puede borrar la suya (pedido del usuario, 2026-09-22).
--
-- Hasta esta fecha, DELETE /evidencias/{id} solo exigía ser miembro del proyecto
-- (ProyectoSecurity.esMiembroDeEvidencia) y borraba el archivo del storage y la fila de una vez: cualquier
-- SENIOR, JUNIOR, GERENTE o SUPERVISOR del proyecto podía borrar lo que hubiera subido cualquier otro. La
-- restricción de autoría se agrega en ProyectoSecurity.esAutorDeEvidencia (código, no en esta migración); acá
-- va la otra mitad, que sí es de esquema: que borrar dejé de ser destructivo.
--
-- eliminado_en NULL significa "vigente" — es el mismo criterio que fase.estado NULL = "Por iniciar" (el enum de
-- 3 valores, HANDOFF.md): la ausencia de marca es el estado normal, no un cuarto valor a parte. Las consultas
-- existentes (el listado del proyecto, los anexos del borrador del MPA) se filtran por eliminado_en IS NULL, así
-- que una evidencia borrada desaparece de todos lados igual que antes, pero el archivo sigue en el storage.
--
-- No se agrega ON DELETE a la FK: mismo criterio que subido_por, que tampoco lo tiene. No hay borrado físico de
-- usuarios en este sistema (Usuario.activo, no DELETE), así que la falta de ON DELETE CASCADE nunca se ejerce
-- en la práctica; y NO ACTION es la postura correcta si algún día lo hubiera, para no perder en silencio quién
-- borró qué.

ALTER TABLE evidencia ADD COLUMN eliminado_en TIMESTAMPTZ;
ALTER TABLE evidencia ADD COLUMN eliminado_por BIGINT REFERENCES usuario(id);

COMMENT ON COLUMN evidencia.eliminado_en IS 'NULL = vigente. No nulo = borrado lógico; el archivo sigue en el storage, no se toca';
COMMENT ON COLUMN evidencia.eliminado_por IS 'Quien la borró. Hoy siempre coincide con subido_por (solo el autor puede borrar), pero se guarda aparte por si ese criterio cambia';
