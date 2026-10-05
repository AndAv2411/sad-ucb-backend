-- Las marcas de «Completo» de los apartados de las fichas de texto (1.1, 1.2 y 2.1), 2026-10-04, pedido del autor.
--
-- Un apartado (un campo de la ficha, o una de sus listas) se da por completo cuando lo marca una persona, no cuando la
-- pantalla lo deduce de que tenga algo escrito: deducirlo hacía que un borrador quedara como «Completo» y se olvidara
-- volver a él. La marca lleva quién la puso y cuándo, como las firmas de la sub-fase.
--
-- `huella` es un resumen del contenido del apartado al marcarlo, que calcula el frontend. Si después el contenido
-- cambia, la huella deja de coincidir y la pantalla lo muestra otra vez «En redacción», sin que el backend tenga que
-- saber cómo se compone cada apartado. Una marca se reemplaza al volver a marcar (una por apartado y sub-fase).

CREATE TABLE apartado_completo (
    id          BIGSERIAL PRIMARY KEY,
    fase_id     BIGINT      NOT NULL REFERENCES fase (id) ON DELETE CASCADE,
    clave       VARCHAR(60) NOT NULL,
    huella      VARCHAR(64) NOT NULL,
    marcado_por BIGINT      NOT NULL REFERENCES usuario (id),
    marcado_en  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_apartado_completo UNIQUE (fase_id, clave)
);
