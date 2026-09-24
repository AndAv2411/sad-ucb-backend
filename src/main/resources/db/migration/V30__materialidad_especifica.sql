-- Materialidad específica por cuenta (pedido del usuario, 2026-09-23), a partir de los dos casos de la cátedra.
--
-- El caso BEBA la calcula así, y la fórmula está escrita en la celda:
--
--     materialidad específica = materialidad de desempeño x RAIZ(saldo de la cuenta / base)
--     1.474.444,37 x RAIZ(10.255.048,79 / 98.296.291,08) = 476.243,09
--
-- El caso MACOFI/SOBOCE hace lo mismo con otra base: 11.300 x RAIZ(1.096.481 / 2.238.364) = 7.908,86.
-- Las cuatro filas del ejemplo de BEBA dan exacto con esta fórmula, así que no es una interpretación nuestra.
--
-- 1. Son VARIAS cuentas, no una: BEBA lista cuatro (banco, dos de cuentas por cobrar y maquinaria). Por eso
--    es una tabla y no unas columnas más en `materialidad`.
--
-- 2. `base_materialidad_especifica` es el denominador, y lo elige el auditor: BEBA usa los ingresos (su
--    propio punto de referencia) y MACOFI el total del activo, cuyo punto de referencia era la utilidad. Su
--    papel rotula esa columna "INGRESO /ACTIVO", o sea que la base se decide, no se deriva del punto de
--    referencia. Va en `materialidad` porque es una sola para todas las cuentas.
--
-- 3. El monto resultante NO se guarda: es función pura de la materialidad de desempeño, el saldo y la base,
--    y un derivado guardado es un derivado que algún día queda desincronizado (mismo criterio que la V19 y
--    que el cálculo del muestreo). Se calcula al vuelo y viaja en la respuesta.
--
-- Todo nullable / opcional: las filas de materialidad que ya existen no tienen nada de esto y siguen válidas.

ALTER TABLE materialidad
    ADD COLUMN base_materialidad_especifica NUMERIC(16,2);

CREATE TABLE materialidad_especifica (
    id              BIGSERIAL PRIMARY KEY,
    materialidad_id BIGINT       NOT NULL REFERENCES materialidad (id) ON DELETE CASCADE,
    cuenta          VARCHAR(200) NOT NULL,
    saldo           NUMERIC(16,2) NOT NULL,
    orden           SMALLINT     NOT NULL
);

CREATE INDEX idx_materialidad_especifica_materialidad ON materialidad_especifica (materialidad_id);
