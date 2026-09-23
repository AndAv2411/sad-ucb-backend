-- El cuestionario de muestreo de la sub-fase 4.2, alineado con la NIA 530 (pedido del usuario, 2026-09-22).
--
-- El cuestionario venía del mockup y mezclaba dos muestreos distintos y cuatro campos de texto libre que no
-- entraban en ningún cálculo. Lo que se corrige, columna por columna:
--
-- 1. factor_confianza (VARCHAR) se va. El auditor tecleaba "95% - 3.0" copiándolo de una tabla impresa, y el
--    backend tenía que adivinar el número de ese texto (FactorConfianza, también eliminado). Ahora el factor de
--    confiabilidad se DERIVA del riesgo -ln(RAI), ver ModeloMuestreoMum: es el mismo número de la tabla del AICPA,
--    pero calculado y trazable en vez de tecleado.
--
-- 2. desviaciones_esperadas se va. Una tasa de desviaciones es del muestreo de ATRIBUTOS, que sirve para pruebas
--    de controles; este módulo hace pruebas de detalle sobre saldos. El campo no se usaba en ningún cálculo, y
--    estar ahí sugería que sí. Su lugar, si algún día se implementan pruebas de controles, es una tabla aparte.
--
-- 3. reduccion_riesgo_pruebas_controles se va: el riesgo de control ya está dentro de
--    riesgo_incorreccion_material (inherente x control, ver ModeloRiesgoAuditoria). Preguntarlo de nuevo contaba
--    dos veces el mismo alivio y daba muestras más chicas de lo que la NIA 530 admite.
--
-- 4. reduccion_riesgo_otros_procedimientos (VARCHAR) se vuelve otros_procedimientos_sustantivos (BOOLEAN): es el
--    único componente del modelo de riesgo que faltaba de verdad -si hay revisión analítica u otra prueba
--    sustantiva sobre la misma afirmación-, y es una pregunta de sí o no, no un texto.
--
-- 5. valor_monetario_poblacion se va: el auditor tecleaba a mano el valor de una población que el sistema ya
--    importó y sumó. Si los dos números no coincidían, el tamaño de muestra se calculaba sobre uno y la selección
--    recorría el otro, y la muestra salía incompleta sin que nadie se enterara. Ahora el valor sale de los
--    elementos importados.
--
-- 6. incorreccion_esperada es nueva: la NIA 530 pide considerar la incorrección esperada al fijar el tamaño, y sin
--    ella la fórmula solo servía para el caso de esperar cero errores.
--
-- 7. arranque_aleatorio y valor_poblacion_sujeta_muestreo son nuevos: fijan la corrida. Con ellos, el intervalo y
--    el tamaño, una muestra ejecutada se puede reconstruir y explicar dos años después, que es lo que pide la NIA
--    230 sobre la documentación. El resto (riesgo de aceptación incorrecta, factor de confiabilidad, factor de
--    expansión) NO se guarda: es función pura del cuestionario, y guardar un derivado abre la puerta a que quede
--    desincronizado -mismo criterio que la V19-. Cambiar el cuestionario ya borra intervalo, tamaño y la muestra.
--
-- 8. justificacion_factor_confianza pasa a llamarse justificacion: ya no justifica un factor tecleado, sino el
--    juicio profesional detrás del cuestionario (NIA 230). El texto que haya se conserva tal cual.
--
-- Migración destructiva a propósito: las columnas que se van no tienen lectura posible en el modelo nuevo. En
-- desarrollo no hay datos de muestreo que preservar; si los hubiera, el cuestionario se vuelve a completar, que es
-- justamente lo que se pide hacer con un muestreo mal documentado.

ALTER TABLE muestreo DROP COLUMN factor_confianza;
ALTER TABLE muestreo DROP COLUMN desviaciones_esperadas;
ALTER TABLE muestreo DROP COLUMN reduccion_riesgo_pruebas_controles;
ALTER TABLE muestreo DROP COLUMN reduccion_riesgo_otros_procedimientos;
ALTER TABLE muestreo DROP COLUMN valor_monetario_poblacion;

ALTER TABLE muestreo RENAME COLUMN justificacion_factor_confianza TO justificacion;

ALTER TABLE muestreo ADD COLUMN otros_procedimientos_sustantivos BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE muestreo ADD COLUMN incorreccion_esperada NUMERIC(14,2);
ALTER TABLE muestreo ADD COLUMN valor_poblacion_sujeta_muestreo NUMERIC(16,2);
ALTER TABLE muestreo ADD COLUMN arranque_aleatorio NUMERIC(16,2);

-- Una muestra ejecutada con el modelo viejo no se puede reinterpretar con el nuevo: el intervalo que hay guardado
-- salió de un factor tecleado que ya no existe. Se invalida para que se vuelva a ejecutar.
UPDATE muestreo SET intervalo_muestreo_calculado = NULL, tamano_muestra = NULL;
DELETE FROM muestreo_elemento;

COMMENT ON COLUMN muestreo.riesgo_incorreccion_material IS 'Riesgo de incorrección material de la afirmación, normalmente copiado de la matriz de 4.3. Con otros_procedimientos_sustantivos determina el riesgo de aceptación incorrecta y, de ahí, el factor de confiabilidad';
COMMENT ON COLUMN muestreo.otros_procedimientos_sustantivos IS 'Si hay otros procedimientos sustantivos (revisión analítica, por ejemplo) sobre la misma afirmación. Reduce a la mitad el riesgo que debe cubrir el muestreo';
COMMENT ON COLUMN muestreo.incorreccion_esperada IS 'Incorrección monetaria que el auditor espera encontrar en la población. Entra a la fórmula ampliada por el factor de expansión del AICPA';
COMMENT ON COLUMN muestreo.valor_poblacion_sujeta_muestreo IS 'Suma de los saldos positivos que no son partida específica, al momento de ejecutar. Es el valor sobre el que se calculó el tamaño de la muestra';
COMMENT ON COLUMN muestreo.arranque_aleatorio IS 'Unidad monetaria donde arrancó la selección sistemática, en [0, intervalo). Junto con el intervalo permite reconstruir la muestra ejecutada';
COMMENT ON COLUMN muestreo.justificacion IS 'Juicio profesional detrás del cuestionario: por qué ese riesgo, esa incorrección esperada, esas partidas específicas (NIA 230)';
