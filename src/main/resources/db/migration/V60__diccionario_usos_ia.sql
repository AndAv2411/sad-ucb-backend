-- En qué sugerencias de la IA se consulta cada documento del diccionario (pedido del autor, 2026-10-09).
--
-- Una lista de códigos de UsoIa (RIESGOS, PROCEDIMIENTOS, ASUNTOS_CLAVE…). Vacía = en todas, también en las que se
-- agreguen después: un documento sin límite alimenta a cualquier uso nuevo sin tocar nada. Se limita a propósito, como
-- la guía de ejemplos de asuntos clave, que solo sirve para la 5.1 y en la 4.3 y la 5.3 desviaba las sugerencias.
ALTER TABLE diccionario_documento ADD COLUMN usos_ia JSONB NOT NULL DEFAULT '[]'::jsonb;
