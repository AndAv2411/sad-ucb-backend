-- Poblaciones de cualquier tipo (2026-10-01). Hasta acá cada registro guardaba solo cuatro datos —número, código,
-- cliente y saldo—, pensados para una cartera de cuentas por cobrar. De un inventario se perdían la cantidad y el costo
-- unitario; de unas facturas, la fecha y el NIT; y el Excel del resultado no traía nada de eso, justo lo que el auditor
-- necesita para ubicar cada ítem.
--
-- Ahora se guarda además la fila completa del Excel (datos), con los nombres de sus columnas (columnas_poblacion) y
-- qué columna cumple cada papel para el sistema (mapeo_poblacion: {"numero": 0, "codigo": 2, "descripcion": 3,
-- "importe": 5}, con null las que no se usaron). Los cuatro campos de siempre se siguen guardando: el sorteo, las
-- partidas específicas y las observaciones trabajan sobre ellos. Las poblaciones importadas antes quedan sin estos
-- datos y se muestran como hasta ahora.

ALTER TABLE muestreo ADD COLUMN columnas_poblacion JSONB;
ALTER TABLE muestreo ADD COLUMN mapeo_poblacion JSONB;
ALTER TABLE poblacion_elemento ADD COLUMN datos JSONB;

-- Un número de registro puede ser más grande que un INT: un N° de factura de 11 cifras se guardaba como 2147483647.
ALTER TABLE poblacion_elemento ALTER COLUMN numero_fila TYPE BIGINT;
ALTER TABLE muestreo_elemento ALTER COLUMN numero_registro TYPE BIGINT;
