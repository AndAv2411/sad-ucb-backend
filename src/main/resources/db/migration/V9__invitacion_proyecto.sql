CREATE TABLE invitacion_proyecto (
    id                  BIGSERIAL PRIMARY KEY,
    proyecto_id         BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    invitado_por        BIGINT NOT NULL REFERENCES usuario(id),
    usuario_invitado_id BIGINT NOT NULL REFERENCES usuario(id),
    rol_propuesto       VARCHAR(20) NOT NULL,
    estado              VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    respondido_en       TIMESTAMPTZ
);

CREATE INDEX idx_invitacion_proyecto_proyecto ON invitacion_proyecto(proyecto_id);
CREATE INDEX idx_invitacion_proyecto_usuario_invitado ON invitacion_proyecto(usuario_invitado_id);

-- Solo una invitación pendiente por usuario+proyecto a la vez.
CREATE UNIQUE INDEX uq_invitacion_pendiente ON invitacion_proyecto(proyecto_id, usuario_invitado_id) WHERE estado = 'PENDIENTE';
