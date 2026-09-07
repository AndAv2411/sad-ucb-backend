-- DELETE /proyectos/{id} fallaba con 500 (DataIntegrityViolationException) apenas el proyecto tenía
-- alguna notificación, entrada de auditoría o consulta RAG asociada — las tres FK originales no
-- tienen ON DELETE, así que Postgres bloquea el borrado del proyecto por defecto (NO ACTION). Con
-- que alguien preparara una sola fase (genera notificación) ya era imborrable.
--
-- Criterio distinto por tabla, no cascade parejo:
--   - notificacion: ON DELETE CASCADE en proyecto_id y fase_id. Una notificación sobre un proyecto
--     que ya no existe no le sirve a nadie.
--   - auditoria_log y rag_consulta_log: ON DELETE SET NULL en proyecto_id, nunca CASCADE. Son
--     registros de trazabilidad — la entrada tiene que sobrevivir al borrado del proyecto, o se
--     pierde el rastro justo de la acción más destructiva del sistema. Ambas columnas ya eran
--     nullable desde el baseline.
--
-- Migración aditiva: no modifica V1__baseline.sql.

ALTER TABLE notificacion DROP CONSTRAINT notificacion_proyecto_id_fkey;
ALTER TABLE notificacion ADD CONSTRAINT notificacion_proyecto_id_fkey
    FOREIGN KEY (proyecto_id) REFERENCES proyecto(id) ON DELETE CASCADE;

ALTER TABLE notificacion DROP CONSTRAINT notificacion_fase_id_fkey;
ALTER TABLE notificacion ADD CONSTRAINT notificacion_fase_id_fkey
    FOREIGN KEY (fase_id) REFERENCES fase(id) ON DELETE CASCADE;

ALTER TABLE auditoria_log DROP CONSTRAINT auditoria_log_proyecto_id_fkey;
ALTER TABLE auditoria_log ADD CONSTRAINT auditoria_log_proyecto_id_fkey
    FOREIGN KEY (proyecto_id) REFERENCES proyecto(id) ON DELETE SET NULL;

ALTER TABLE rag_consulta_log DROP CONSTRAINT rag_consulta_log_proyecto_id_fkey;
ALTER TABLE rag_consulta_log ADD CONSTRAINT rag_consulta_log_proyecto_id_fkey
    FOREIGN KEY (proyecto_id) REFERENCES proyecto(id) ON DELETE SET NULL;
