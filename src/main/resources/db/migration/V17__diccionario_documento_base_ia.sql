-- Base de conocimiento de la IA (RAG) gestionada desde el diccionario (decisión del 2026-09-11): el
-- SUPERADMIN marca qué documentos consulta la IA y el servicio de IA los fragmenta e indexa en
-- nia_fragmento. Reemplaza la "carga inicial" única de POST /ia/indexar-nia que proponía HANDOFF.md §7.
--
-- estado_ia: NULL = el documento no forma parte de la base de la IA, la misma convención de fase.estado
-- (NULL = "Por iniciar"). fragmentos_ia: cuántos fragmentos tiene hoy en esa base. Se conserva si una
-- reindexación falla, porque el servicio de IA reemplaza los fragmentos de forma atómica y un fallo deja
-- los anteriores.
ALTER TABLE diccionario_documento
    ADD COLUMN estado_ia     VARCHAR(20) CHECK (estado_ia IN ('INDEXANDO', 'INDEXADO', 'ERROR')),
    ADD COLUMN fragmentos_ia INTEGER;

-- De qué documento sale cada fragmento, para reindexarlo o retirarlo por separado. El servicio de IA sigue
-- siendo el único que inserta y borra fragmentos; el ON DELETE CASCADE cubre la eliminación del documento
-- del diccionario, para que no queden fragmentos huérfanos aunque la IA esté caída. NOT NULL: todo
-- fragmento sale de un documento, y la tabla está vacía (nada la escribió todavía).
ALTER TABLE nia_fragmento
    ADD COLUMN documento_id BIGINT NOT NULL REFERENCES diccionario_documento(id) ON DELETE CASCADE;
CREATE INDEX idx_nia_fragmento_documento ON nia_fragmento(documento_id);
