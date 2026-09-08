-- El Content-Disposition de la descarga usaba el nombre visible del registro (nombre a elección del
-- SUPERADMIN al subir), sin extensión, así que el archivo bajaba sin ella. Se guarda el nombre del
-- archivo tal como llegó en el multipart para poder tomar su extensión real al armar la descarga.
-- Nullable: los VIDEO no tienen archivo, y las filas DOCUMENTO subidas antes de esta migración tampoco
-- lo tienen — la descarga cae al comportamiento anterior (sin extensión) solo para esas filas viejas.
ALTER TABLE diccionario_documento ADD COLUMN nombre_archivo_original VARCHAR(255);
