-- El rango del % de desempeño (pedido del usuario, 2026-09-23), a partir del ejemplo de la cátedra: en la
-- materialidad de desempeño se **elige primero un rango** ("rango % para no PIE": 70 % a 80 %) y después el
-- % usado dentro de él (75 %). Es el mismo esquema que el rango PIE de la materialidad global.
--
-- Mismos tipos que rango_pie_min/max (NUMERIC(5,2), en puntos porcentuales: 70,00 = 70 %). Nullable a propósito:
-- las filas existentes ya tienen porcentaje_desempeno sin rango, y no se les inventa uno.

ALTER TABLE materialidad
    ADD COLUMN rango_desempeno_min NUMERIC(5,2),
    ADD COLUMN rango_desempeno_max NUMERIC(5,2);
