-- El banco de preguntas de control interno (2026-10-08, pedido de auditoría): preguntas que el administrador mantiene
-- y que cualquier miembro agrega a un ciclo de la 3.1 con un clic, en vez de escribirlas. Era la idea original del
-- sistema; se retomó porque ya no hay distintos formatos de cuestionario: solo cuenta el texto de la pregunta.
--
-- `ciclo` es la etiqueta del grupo («Ventas y cuentas por cobrar»), texto libre: los ciclos de cada proyecto son
-- suyos y se llaman como el equipo quiera; la pantalla propone el grupo que se llama como el ciclo.
--
-- Agregar desde el banco COPIA el texto en cuestionario_pregunta, como una pregunta escrita a mano (PENDIENTE, con
-- su revisión): editar o borrar la pregunta del banco no toca las de los proyectos, que pueden estar ya revisadas.
-- banco_pregunta_id queda solo para mostrar «Del banco» y para no agregar la misma dos veces.
CREATE TABLE banco_pregunta (
    id             BIGSERIAL PRIMARY KEY,
    ciclo          VARCHAR(200) NOT NULL,
    texto          TEXT         NOT NULL,
    creado_por     BIGINT REFERENCES usuario (id) ON DELETE SET NULL,
    creado_en      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    actualizado_en TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_banco_pregunta_ciclo ON banco_pregunta (ciclo);

ALTER TABLE cuestionario_pregunta
    ADD COLUMN banco_pregunta_id BIGINT REFERENCES banco_pregunta (id) ON DELETE SET NULL;

-- Las 12 preguntas del «Checklist control interno · Ventas y cuentas por cobrar · Parcial» que mandó auditoría, en su
-- orden y sin la numeración. Su escala de 0 a 4 no se carga: en la 3.1 se revisa la pregunta, no se responde.
INSERT INTO banco_pregunta (ciclo, texto) VALUES
    ('Ventas y cuentas por cobrar', 'Los procesos críticos de la empresa están identificados.'),
    ('Ventas y cuentas por cobrar', 'Los procesos principales tienen pasos definidos.'),
    ('Ventas y cuentas por cobrar', 'Los responsables conocen dónde comienza y termina su actividad.'),
    ('Ventas y cuentas por cobrar', 'Existen criterios para atender excepciones.'),
    ('Ventas y cuentas por cobrar', 'La operación puede continuar cuando falta una persona clave.'),
    ('Ventas y cuentas por cobrar', 'Los procesos se revisan periódicamente.'),
    ('Ventas y cuentas por cobrar', 'Las autorizaciones dejan evidencia.'),
    ('Ventas y cuentas por cobrar', 'Las compras y gastos siguen un flujo definido.'),
    ('Ventas y cuentas por cobrar', 'Los documentos se localizan con rapidez.'),
    ('Ventas y cuentas por cobrar', 'Los inventarios o activos tienen controles consistentes.'),
    ('Ventas y cuentas por cobrar', 'Las incidencias tienen responsable y fecha de seguimiento.'),
    ('Ventas y cuentas por cobrar', 'La dirección puede conocer pendientes sin preguntar a varias personas.');
