-- La ficha de la prueba del muestreo (pedido del usuario, 2026-09-23).
--
-- La hoja MUESTREO del caso MACOFI/SOBOCE tiene dos mitades. La de abajo -intervalo, tamaño, selección- ya
-- estaba. La de arriba describe QUÉ prueba es, y no existía: sus siete respuestas caían todas en el único
-- campo `justificacion`, que quedó de cajón de sastre. Son lo que convierte la sub-fase en un papel de
-- trabajo de verdad, y lo que un revisor necesita para saber qué se probó y cómo.
--
-- Fila por fila de su papel (entre paréntesis, la respuesta del caso):
--
--   finalidad_prueba   "Asegurar la existencia de cuentas a cobrar mediante seleccion de una muestra de
--                       saldos y envio de cartas de confirmacion"        <- esta viene del caso BEBA
--   cuenta_examinada   "ACTIVOS FIJOS E INTANGIBLES"
--   objetivo_prueba    "Los bienes raices que aparecen en el balance son propiedad de la entidad"
--                      (es la AFIRMACIÓN que se prueba: existencia, derechos y obligaciones...)
--   poblacion_probada  "LA EXISTENCIA DE LOS ACTIVOS FIJOS"
--   unidad_muestreo    "SALDOS DE CUENTA SEGUN REGISTROS EN LIBROS"
--   procedimiento      "Inspeccionar escrituras, contratos de compra, documentos legales, polizas de
--                       seguro, actas y correspondencia relacionada"
--   definicion_error   "DIFERENCIA DE LO RECONTADO CON LO REGISTRADO"
--
-- TEXT y no VARCHAR(n) a propósito: son respuestas en prosa y de largo imprevisible. Un VARCHAR corto acá
-- repetiría el problema que costó la V16 (`estructura_propiedad` de 60 caracteres, que daba un 500 opaco al
-- escribir una frase honesta). El tope real lo pone @Size en el DTO, así que pasarse da 400 y no 500.
--
-- Todas nullable: las filas de muestreo que ya existen no tienen nada de esto y siguen válidas. `justificacion`
-- se queda como está -el juicio profesional detrás del cuestionario, NIA 230- y no se reparte entre estas.

ALTER TABLE muestreo
    ADD COLUMN finalidad_prueba  TEXT,
    ADD COLUMN cuenta_examinada  TEXT,
    ADD COLUMN objetivo_prueba   TEXT,
    ADD COLUMN poblacion_probada TEXT,
    ADD COLUMN unidad_muestreo   TEXT,
    ADD COLUMN procedimiento     TEXT,
    ADD COLUMN definicion_error  TEXT;
