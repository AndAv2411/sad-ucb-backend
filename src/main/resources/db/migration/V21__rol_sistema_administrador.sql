-- El rol de sistema SUPERADMIN pasa a llamarse ADMINISTRADOR.
--
-- "Superadmin" prometía más de lo que el rol debe ser: administra el sistema (usuarios, diccionario,
-- base de conocimiento de la IA), no manda sobre el trabajo de auditoría. La migración V22 le quita
-- además la escritura sobre proyectos donde no es miembro; el nombre acompaña a esa decisión.
--
-- El valor viejo NO se conserva como alias: el único cliente de la API es el frontend de este mismo
-- trabajo y se actualiza junto con esta migración, así que un segundo valor aceptado solo dejaría
-- filas mezcladas.
--
-- Orden obligado: el CHECK de V1 no admite el valor nuevo, así que hay que soltarlo ANTES del UPDATE
-- y recrearlo después. Se recrea con nombre explícito (chk_usuario_rol_sistema) en vez del generado
-- por Postgres (usuario_rol_sistema_check), siguiendo la convención del resto del esquema
-- (chk_proyecto_periodo, etc.) — así la próxima migración que lo toque no depende de un nombre
-- automático.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE usuario DROP CONSTRAINT usuario_rol_sistema_check;

UPDATE usuario SET rol_sistema = 'ADMINISTRADOR' WHERE rol_sistema = 'SUPERADMIN';

ALTER TABLE usuario ADD CONSTRAINT chk_usuario_rol_sistema
    CHECK (rol_sistema IN ('ADMINISTRADOR', 'USUARIO'));

COMMENT ON COLUMN usuario.rol_sistema IS 'Rol a nivel sistema. ADMINISTRADOR gestiona usuarios y el diccionario, y ve todos los proyectos en modo lectura; USUARIO accede según su rol en cada proyecto (proyecto_miembro.rol)';
