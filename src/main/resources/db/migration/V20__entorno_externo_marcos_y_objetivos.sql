-- Desdoblamiento del marco regulatorio y objetivos del negocio en la sub-fase 1.1.
--
-- marco_regulatorio_especifico mezclaba dos cosas que en auditoría son distintas: el entorno legal
-- del NEGOCIO (quién regula a la entidad y qué le exige: ASFI, la Ley 393, el SIN, licencias) y el
-- marco técnico del TRABAJO (bajo qué normas se preparan los estados financieros —NIIF, NIIF para
-- las PYMES— y bajo cuáles se auditan —NIA—). La confusión estaba hasta en los tests: MpaController
-- sembraba "NIA" en el campo de regulación sectorial.
--
-- Se RENOMBRA en vez de crear una columna nueva y migrar el dato: RENAME COLUMN conserva el
-- contenido, el tipo y los permisos, y es una sola operación de catálogo. El único cliente de la
-- API es el frontend de este mismo trabajo, que se actualiza junto con esta migración.
--
-- El texto ya cargado NO se parte automáticamente. Puede traer las dos cosas mezcladas y no hay
-- forma de separarlo bien sin leerlo: marco_normativo nace NULL y lo completa el usuario, igual que
-- riesgo_control en V19.
--
-- objetivos_estrategias es un campo nuevo de la 1.1 (objetivos, estrategias y riesgos del negocio).
-- Va al documento del MPA y es el insumo natural de la matriz de riesgos de la 4.3: es lo único del
-- conocimiento de la entidad que no se puede resolver adjuntando un archivo de respaldo.
--
-- Los dos COMMENT ON COLUMN son deliberados: en castellano "regulatorio" y "normativo" se leen casi
-- como sinónimos, y esa ambigüedad es justamente el motivo de este cambio. Además los scripts
-- sad_ucb_postgresql.sql / sad_ucb_vertabelo.sql están congelados en V8, así que la base viva es
-- hoy la única referencia actualizada del esquema.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE entorno_externo RENAME COLUMN marco_regulatorio_especifico TO marco_regulatorio;

ALTER TABLE entorno_externo ADD COLUMN marco_normativo TEXT;

ALTER TABLE entorno_externo ADD COLUMN objetivos_estrategias TEXT;

COMMENT ON COLUMN entorno_externo.marco_regulatorio IS 'Entorno legal del NEGOCIO: leyes, entes reguladores, licencias y obligaciones sectoriales o tributarias que rigen a la entidad auditada (ASFI, Ley 393, SIN)';
COMMENT ON COLUMN entorno_externo.marco_normativo IS 'Marco técnico del TRABAJO: marco de información financiera bajo el que se preparan los estados financieros (NIIF, NIIF para las PYMES, normas locales) y normas de auditoría aplicables (NIA)';
COMMENT ON COLUMN entorno_externo.objetivos_estrategias IS 'Objetivos, estrategias y riesgos del negocio. Alimenta el numeral 1 del MPA y la identificación de riesgos de la sub-fase 4.3';
