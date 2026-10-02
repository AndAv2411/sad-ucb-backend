-- Quién hizo la acción que avisa la notificación (pedido del autor, 2026-10-02): «que se pueda ver cuál es el
-- usuario que hizo la acción». Lo pone NotificacionService con el usuario de la sesión, sin tocar a quienes notifican.
-- Las notificaciones anteriores quedan sin autor (NULL), y una notificación del propio sistema también.
ALTER TABLE notificacion ADD COLUMN actor_id BIGINT REFERENCES usuario(id) ON DELETE SET NULL;
