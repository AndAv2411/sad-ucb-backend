-- Reemplaza el enfoque de V12 (marca de tiempo) por un contador entero: comparar contra un timestamp
-- con precision de segundos (el limite real del claim "iat" de un JWT, RFC 7519 NumericDate) deja una
-- ventana de un segundo en la que un token viejo puede seguir pareciendo valido si se emitio en el mismo
-- segundo que el cambio de contraseña. Un contador entero no tiene esa ambiguedad: se compara por
-- igualdad exacta contra el claim "gen" que cada token lleva grabado desde que se emite.
ALTER TABLE usuario ADD COLUMN token_generacion INTEGER NOT NULL DEFAULT 0;
ALTER TABLE usuario DROP COLUMN tokens_validos_desde;
