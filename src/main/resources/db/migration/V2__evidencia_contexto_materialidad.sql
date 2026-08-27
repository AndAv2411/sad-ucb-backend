-- Agrega 'materialidad' al CHECK de evidencia.contexto, para poder subir el Excel detallado
-- de cálculo de materialidad como evidencia con un contexto propio. Ninguno de los valores
-- existentes le corresponde: 'analisis_riesgo' está reservado para la fase 1.2 (naturaleza de
-- la entidad, HANDOFF.md §8) y 'estados_financieros' es para los EEFF que la fase 4.1 pide por
-- separado, no para el cálculo de materialidad en sí.
--
-- Migración aditiva: no modifica V1__baseline.sql (fuente de verdad verbatim).

ALTER TABLE evidencia DROP CONSTRAINT evidencia_contexto_check;

ALTER TABLE evidencia ADD CONSTRAINT evidencia_contexto_check CHECK (contexto IN (
    'cuestionario_ci', 'flujograma', 'analisis_riesgo',
    'estados_financieros', 'poblacion_muestreo',
    'mpa_borrador', 'mpa_final', 'programa_auditoria', 'otro',
    'materialidad'
));
