-- La cita de una sugerencia de la IA es la fuente del fragmento, no una norma que el texto menciona (2026-10-08,
-- pedido del autor: «mejor ser transparentes»). Si el documento es una norma, la cita sigue siendo «NIA 315»; si
-- no lo es (una guía, un anexo de ejemplos), es el nombre que el documento tiene en el diccionario, que llega a
-- 200 caracteres (diccionario_documento.nombre). Antes una guía de ejemplos de asuntos clave quedaba citada entera
-- como «NIA 701». Las referencias escritas a mano siguen valiendo igual: solo se ensancha la columna.
ALTER TABLE riesgo ALTER COLUMN referencia_nia TYPE VARCHAR(200);
ALTER TABLE procedimiento_auditoria ALTER COLUMN referencia_nia TYPE VARCHAR(200);
