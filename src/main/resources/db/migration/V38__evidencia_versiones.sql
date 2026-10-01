-- Observación de auditoría tras la presentación del 2026-09-30: cualquier miembro del equipo puede subir una versión
-- nueva de un archivo adjunto, aunque lo haya subido otro, y queda registrado.
--
-- Cada versión es una fila de evidencia, con su propio archivo en el storage. La nueva apunta a la que reemplaza
-- (anterior_id) y la anterior queda marcada con reemplazada_en: deja de listarse, pero se puede descargar desde el
-- historial de versiones. El listado muestra solo la vigente (reemplazada_en y eliminado_en en NULL).
--
-- Borrar sigue siendo de quien subió el archivo, y ahora de la versión vigente: si tiene una anterior, la anterior
-- vuelve a quedar vigente. Así nadie pierde lo que subió otro.

ALTER TABLE evidencia ADD COLUMN version SMALLINT NOT NULL DEFAULT 1;
ALTER TABLE evidencia ADD COLUMN anterior_id BIGINT REFERENCES evidencia(id);
ALTER TABLE evidencia ADD COLUMN reemplazada_en TIMESTAMPTZ;

-- Una versión tiene a lo sumo una sucesora vigente: dos personas que suben a la vez una versión nueva del mismo
-- archivo no pueden dejar dos ramas. La segunda recibe 409 en vez de partir el historial.
CREATE UNIQUE INDEX uq_evidencia_sucesora ON evidencia(anterior_id) WHERE eliminado_en IS NULL;
