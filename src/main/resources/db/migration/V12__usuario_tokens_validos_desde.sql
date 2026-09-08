-- Marca de tiempo usada para invalidar de una sola vez todos los tokens (access y refresh) emitidos
-- antes de este instante: al cambiar la contraseña se actualiza a "ahora", y JwtAuthenticationFilter /
-- AuthService.refrescar rechazan cualquier token cuyo "iat" sea anterior. Se retropobla con una fecha
-- muy antigua para no invalidar las sesiones ya abiertas de las cuentas existentes.
ALTER TABLE usuario ADD COLUMN tokens_validos_desde TIMESTAMPTZ NOT NULL DEFAULT '1970-01-01T00:00:00Z';
