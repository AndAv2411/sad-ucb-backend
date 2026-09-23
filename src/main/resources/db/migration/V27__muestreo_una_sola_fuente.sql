-- Simplificación del muestreo, pedida el mismo día que la V26: que solo queden los campos que valen.
--
-- La V26 dejó cuatro columnas para describir una corrida ejecutada: valor_poblacion_sujeta_muestreo,
-- intervalo_muestreo_calculado, tamano_muestra y arranque_aleatorio. Tres de esas cuatro son DERIVADAS, y
-- derivadas de datos que ya están en la fila: el intervalo y el tamaño salen del cuestionario más los saldos
-- importados, con la cuenta de ModeloMuestreoMum.
--
-- Guardarlas no agrega nada y sí abre el problema de siempre, el mismo que causó el bug que se arregló en la
-- V26 (un valor de población tecleado que no coincidía con el importado): dos fuentes para el mismo número, que
-- algún día se separan. Acá ni siquiera se pueden separar de forma interesante, porque cualquier cambio que
-- afecte el cálculo -guardar el cuestionario, importar otra población, marcar partidas específicas- ya borra la
-- corrida entera. Mientras hay corrida, lo guardado y lo calculado son iguales por construcción.
--
-- Queda arranque_aleatorio, que es el único dato de una corrida que NO se puede recalcular: es el azar. Con él,
-- el intervalo derivado y la población ordenada por número de fila, la muestra se reconstruye igual (NIA 230). Y
-- de paso sirve de marca: arranque_aleatorio no nulo significa "esta muestra se ejecutó".
--
-- Mismo criterio que la V19 con el riesgo de incorrección material, que tampoco se guarda por ser función pura
-- de otros dos campos.

ALTER TABLE muestreo DROP COLUMN valor_poblacion_sujeta_muestreo;
ALTER TABLE muestreo DROP COLUMN intervalo_muestreo_calculado;
ALTER TABLE muestreo DROP COLUMN tamano_muestra;

COMMENT ON COLUMN muestreo.arranque_aleatorio IS 'Unidad monetaria donde arrancó la selección sistemática, en [0, intervalo). Es lo único de una corrida que no se puede recalcular, y marca que la muestra se ejecutó: el intervalo y el tamaño se derivan del cuestionario';
