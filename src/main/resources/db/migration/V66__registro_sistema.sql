-- «Estado del sistema» (pedido del panelista, 2026-10-16): los errores técnicos recientes, para quien quede a cargo de
-- IT. No es la bitácora del sistema (auditoria_log), que registra actividad de negocio: acá van los 500 del backend,
-- las fallas del servicio de IA y los errores que el frontend reporta desde el navegador. Cada uno con la referencia
-- que se le mostró al usuario («ref. A7F3K2QD»). Sin cuerpos de peticiones, contraseñas ni tokens; se purga sola
-- (sad-ucb.sistema.retencion-dias). Las reglas están en RegistroSistemaService.
CREATE TABLE registro_sistema (
    id          BIGSERIAL PRIMARY KEY,
    creado_en   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    origen      VARCHAR(10)   NOT NULL CHECK (origen IN ('BACKEND', 'FRONTEND', 'IA')),
    nivel       VARCHAR(12)   NOT NULL CHECK (nivel IN ('ERROR', 'ADVERTENCIA')),
    referencia  VARCHAR(16),
    mensaje     VARCHAR(1000) NOT NULL,
    detalle     TEXT,
    ruta        VARCHAR(500),
    estado_http SMALLINT,
    usuario_id  BIGINT REFERENCES usuario (id) ON DELETE SET NULL,
    navegador   VARCHAR(300)
);

CREATE INDEX idx_registro_sistema_creado ON registro_sistema (creado_en DESC);
CREATE INDEX idx_registro_sistema_referencia ON registro_sistema (referencia);
