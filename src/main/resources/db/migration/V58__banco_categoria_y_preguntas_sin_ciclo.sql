-- El banco de preguntas habla de categorías, no de ciclos, y una pregunta de la 3.1 puede no tener ciclo (2026-10-09,
-- pedido del autor).
--
-- 1. Los ciclos son de cada proyecto, con los nombres que el equipo quiera: el grupo de una pregunta del banco es una
--    categoría que pone el administrador (texto libre), como el distintivo del diccionario. Al agregarla a la 3.1, el
--    usuario elige el ciclo. Las 12 sembradas quedan en la categoría «Ventas y cuentas por cobrar», el nombre del
--    checklist de donde salieron.
ALTER TABLE banco_pregunta RENAME COLUMN ciclo TO categoria;
ALTER INDEX idx_banco_pregunta_ciclo RENAME TO idx_banco_pregunta_categoria;

-- 2. Una pregunta de la 3.1 sin ciclo: se agrega del banco «sin ciclo» o se escribe en esa sección. Se muestra aparte,
--    como los archivos sin ciclo, y cuenta igual para las firmas. La FK sigue en cascada: borrar un ciclo borra las
--    suyas, y las sin ciclo no dependen de ninguno.
ALTER TABLE cuestionario_pregunta ALTER COLUMN ciclo_id DROP NOT NULL;
