-- ============================================================================
-- SAD-UCB - Sistema de Auditoría Digital UCB
-- Script de creación de base de datos - VERSIÓN COMPATIBLE CON VERTABELO
-- Versión: ACTUALIZADA al 1 de septiembre de 2026 - refleja el estado real de la
-- base tras aplicar las migraciones V1 (baseline) a V8 de Flyway
-- (src/main/resources/db/migration/). Documentación/referencia de diseño; no lo
-- lee Docker ni Flyway en tiempo de ejecución. Ver NEXT_STEPS.md para el detalle
-- de cada migración (V2-V8).
--
-- Diferencias respecto a la versión PostgreSQL nativa (sad_ucb_postgresql.sql):
--   1. PKs con "GENERATED ALWAYS AS IDENTITY" en vez de BIGSERIAL
--      (Vertabelo no reconoce BIGSERIAL, solo el estándar SQL IDENTITY)
--   2. riesgo.puntuacion es una columna normal (no generada por expresión),
--      calculada por el backend como impacto * probabilidad
--      (Vertabelo no soporta "GENERATED ALWAYS AS (expresión) STORED")
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- ============================================================================
-- MÓDULO 1: SEGURIDAD
-- ============================================================================

CREATE TABLE usuario (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre              VARCHAR(150) NOT NULL,
    email               VARCHAR(150) NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    rol_sistema         VARCHAR(20)  NOT NULL DEFAULT 'USUARIO'
                            CHECK (rol_sistema IN ('SUPERADMIN', 'USUARIO')),
    activo              BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en      TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON COLUMN usuario.activo IS 'Borrado lógico. false = usuario desactivado';

CREATE TABLE token_revocado (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT NOT NULL REFERENCES usuario(id),
    token_jti       VARCHAR(255) NOT NULL UNIQUE,
    revocado_en     TIMESTAMPTZ NOT NULL DEFAULT now(),
    expira_en       TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_token_revocado_usuario ON token_revocado(usuario_id);

-- ============================================================================
-- MÓDULO 2: PROYECTOS Y RBAC
-- ============================================================================

CREATE TABLE proyecto (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre                  VARCHAR(200) NOT NULL,
    razon_social            VARCHAR(200) NOT NULL,
    fecha_inicio            DATE NOT NULL,
    fecha_fin               DATE NOT NULL,
    horas_presupuestadas    NUMERIC(8,2),
    moneda                  VARCHAR(10) NOT NULL DEFAULT 'BOB'
                                CHECK (moneda IN ('BOB', 'USD')),
    estado                  VARCHAR(20) NOT NULL DEFAULT 'POR_INICIAR'
                                CHECK (estado IN ('POR_INICIAR', 'EN_PROCESO', 'EN_REVISION', 'TERMINADO')),
    creado_por              BIGINT NOT NULL REFERENCES usuario(id),
    creado_en               TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_proyecto_fechas CHECK (fecha_fin >= fecha_inicio)
);
COMMENT ON COLUMN proyecto.estado IS 'Estado agregado del proyecto, actualizado por el servicio de Flujo de Trabajo al cambiar el estado de sus fases';

CREATE TABLE proyecto_miembro (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id     BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    usuario_id      BIGINT NOT NULL REFERENCES usuario(id),
    rol             VARCHAR(20) NOT NULL
                        CHECK (rol IN ('GERENTE', 'SUPERVISOR', 'SENIOR', 'JUNIOR')),
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (proyecto_id, usuario_id)
);
CREATE INDEX idx_proyecto_miembro_usuario ON proyecto_miembro(usuario_id);

-- ============================================================================
-- MÓDULO 3: FASES Y APROBACIONES
-- ============================================================================

CREATE TABLE fase (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id             BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    fase_padre              SMALLINT NOT NULL CHECK (fase_padre BETWEEN 1 AND 5),
    codigo                  VARCHAR(4) NOT NULL,
    nombre                  VARCHAR(150) NOT NULL,
    orden                   SMALLINT NOT NULL,
    estado                  VARCHAR(20)
                                CHECK (estado IN ('PREPARADO', 'APROBADO', 'OBSERVADO')),
    preparado_por           BIGINT REFERENCES usuario(id),
    preparado_en            TIMESTAMPTZ,
    revisado_por            BIGINT REFERENCES usuario(id),
    revisado_en             TIMESTAMPTZ,
    comentario_observacion  TEXT,
    creado_en               TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (proyecto_id, codigo)
);
COMMENT ON COLUMN fase.estado IS 'NULL = Por iniciar (no es un 4to valor, es ausencia de estado). PREPARADO se muestra en UI como "En revisión"';
CREATE INDEX idx_fase_proyecto ON fase(proyecto_id);

CREATE TABLE fase_historial (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id             BIGINT NOT NULL REFERENCES fase(id) ON DELETE CASCADE,
    estado_anterior     VARCHAR(20),
    estado_nuevo        VARCHAR(20) NOT NULL,
    comentario          TEXT,
    usuario_id          BIGINT NOT NULL REFERENCES usuario(id),
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_fase_historial_fase ON fase_historial(fase_id);

-- ============================================================================
-- MÓDULO 4: CONTENIDO DE FASES
-- ============================================================================

CREATE TABLE ciclo_auditoria (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    nombre      VARCHAR(150) NOT NULL,
    descripcion TEXT,
    creado_en   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (proyecto_id, nombre)
);
CREATE INDEX idx_ciclo_auditoria_proyecto ON ciclo_auditoria(proyecto_id);
COMMENT ON TABLE ciclo_auditoria IS 'Catálogo de ciclos de negocio por proyecto (compras, ventas, nómina...), para emparejar evidencia del mismo ciclo (ej. cuestionario CI y flujograma) sin obligar a que ambos existan';

CREATE TABLE evidencia (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id     BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    fase_id         BIGINT REFERENCES fase(id) ON DELETE CASCADE,
    ciclo_id        BIGINT REFERENCES ciclo_auditoria(id) ON DELETE SET NULL,
    contexto        VARCHAR(40) NOT NULL
                        CHECK (contexto IN (
                            'cuestionario_ci', 'flujograma', 'analisis_riesgo',
                            'estados_financieros', 'poblacion_muestreo',
                            'mpa_borrador', 'mpa_final', 'programa_auditoria', 'otro',
                            'materialidad'
                        )),
    nombre_archivo  VARCHAR(255) NOT NULL,
    url_storage     VARCHAR(500) NOT NULL,
    tipo_mime       VARCHAR(100),
    tamano_bytes    BIGINT,
    subido_por      BIGINT NOT NULL REFERENCES usuario(id),
    subido_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_evidencia_proyecto ON evidencia(proyecto_id);
CREATE INDEX idx_evidencia_fase ON evidencia(fase_id);
CREATE INDEX idx_evidencia_contexto ON evidencia(contexto);
CREATE INDEX idx_evidencia_ciclo ON evidencia(ciclo_id);

CREATE TABLE entorno_externo (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                         BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    sector_economico                TEXT,
    marco_regulatorio_especifico    TEXT,
    factores_economicos_actuales    TEXT,
    actualizado_en                  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE entorno_externo_competidor (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entorno_externo_id  BIGINT NOT NULL REFERENCES entorno_externo(id) ON DELETE CASCADE,
    razon_social        VARCHAR(200) NOT NULL,
    orden               SMALLINT NOT NULL DEFAULT 0
);

CREATE TABLE naturaleza_entidad (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                 BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    actividad_principal     TEXT,
    estructura_propiedad    VARCHAR(60),
    principales_clientes    TEXT,
    actualizado_en          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE alcance_objetivo (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                 BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    objetivo_principal      TEXT,
    objetivos_especificos   TEXT,
    alcance_trabajo         TEXT,
    actualizado_en          TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON COLUMN alcance_objetivo.alcance_trabajo IS 'Texto único (reemplaza la antigua lista de "alcances" múltiples)';

CREATE TABLE equipo_encargo (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    alcance_objetivo_id     BIGINT NOT NULL REFERENCES alcance_objetivo(id) ON DELETE CASCADE,
    nombre                  VARCHAR(150) NOT NULL,
    cargo                   VARCHAR(100),
    responsabilidad         VARCHAR(255),
    orden                   SMALLINT NOT NULL DEFAULT 0
);

CREATE TABLE tiempo_recurso (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                         BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    presupuesto                     NUMERIC(12,2),
    moneda                          VARCHAR(10) DEFAULT 'BOB' CHECK (moneda IN ('BOB', 'USD')),
    fecha_inicio                    DATE,
    fecha_fin                       DATE,
    fecha_trabajo_campo_inicio      DATE,
    fecha_trabajo_campo_fin         DATE,
    fecha_reunion_cierre_gerencia   DATE,
    actualizado_en                  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE tiempo_recurso_sucursal (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tiempo_recurso_id   BIGINT NOT NULL REFERENCES tiempo_recurso(id) ON DELETE CASCADE,
    nombre_sucursal     VARCHAR(150) NOT NULL,
    orden               SMALLINT NOT NULL DEFAULT 0
);

CREATE TABLE tiempo_recurso_entregable (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tiempo_recurso_id   BIGINT NOT NULL REFERENCES tiempo_recurso(id) ON DELETE CASCADE,
    tipo_entregable     VARCHAR(40) NOT NULL
                            CHECK (tipo_entregable IN ('DICTAMEN', 'CARTA_CONTROL_INTERNO', 'INFORME_FISCAL')),
    UNIQUE (tiempo_recurso_id, tipo_entregable)
);

-- Nota: Fases 3.1 (Cuestionarios CI) y 3.2 (Flujogramas) NO tienen tabla propia.
-- Se gestionan únicamente vía `fase` + `evidencia` (contexto = 'cuestionario_ci' / 'flujograma').

-- ============================================================================
-- MÓDULO 5: RIESGOS
-- ============================================================================

CREATE TABLE materialidad (
    id                              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                         BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    empresa_pie                     BOOLEAN NOT NULL DEFAULT FALSE,
    punto_referencia                VARCHAR(60),
    valor_base                      NUMERIC(14,2),
    rango_pie_min                   NUMERIC(5,2),
    rango_pie_max                   NUMERIC(5,2),
    porcentaje_seleccionado         NUMERIC(5,2),
    materialidad_criterio_min       NUMERIC(14,2),
    materialidad_criterio_max       NUMERIC(14,2),
    valor_calculado                 NUMERIC(14,2),
    valor_redondeado                NUMERIC(14,2),
    porcentaje_desempeno            NUMERIC(5,2),
    valor_desempeno_calculado       NUMERIC(14,2),
    valor_desempeno_redondeado      NUMERIC(14,2),
    actualizado_en                  TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON COLUMN materialidad.porcentaje_desempeno IS 'Paso 2 del cálculo: % sobre valor_redondeado (materialidad global ya redondeada), típicamente 70-80%';

CREATE TABLE riesgo (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id             BIGINT NOT NULL REFERENCES fase(id) ON DELETE CASCADE,
    descripcion         TEXT NOT NULL,
    categoria           VARCHAR(60),
    manejo_riesgo       VARCHAR(30)
                            CHECK (manejo_riesgo IN ('MITIGAR', 'ACEPTAR', 'TRANSFERIR', 'EVITAR')),
    impacto             SMALLINT CHECK (impacto BETWEEN 1 AND 5),
    probabilidad        SMALLINT CHECK (probabilidad BETWEEN 1 AND 5),
    puntuacion          SMALLINT, -- Vertabelo no soporta columnas generadas con expresión; calculado por el backend (impacto * probabilidad)
    estrategia_control  TEXT,
    comentarios         TEXT,
    sugerido_por_ia     BOOLEAN NOT NULL DEFAULT FALSE,
    referencia_nia      VARCHAR(50),
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    actualizado_en      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_riesgo_fase ON riesgo(fase_id);
COMMENT ON TABLE riesgo IS 'Matriz de riesgos. El "mapa de calor" se calcula en consulta a partir de impacto x probabilidad, no requiere tabla propia';

-- ============================================================================
-- MÓDULO 6: MUESTREO
-- ============================================================================

CREATE TABLE muestreo (
    id                                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id                                 BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    poblacion_nombre                        VARCHAR(150),
    total_registros_poblacion               INT,
    total_monto_poblacion                   NUMERIC(16,2),
    valor_monetario_poblacion               NUMERIC(16,2),
    materialidad_ejecucion                  NUMERIC(14,2),
    factor_confianza                        VARCHAR(20),
    justificacion_factor_confianza          TEXT,
    desviaciones_esperadas                  VARCHAR(60),
    riesgo_incorreccion_material            VARCHAR(20)
                                                CHECK (riesgo_incorreccion_material IN ('ALTO', 'MODERADO', 'BAJO')),
    reduccion_riesgo_pruebas_controles      VARCHAR(60),
    reduccion_riesgo_otros_procedimientos   VARCHAR(60),
    intervalo_muestreo_calculado            NUMERIC(16,2),
    tamano_muestra                          INT,
    actualizado_en                          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE poblacion_elemento (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    muestreo_id     BIGINT NOT NULL REFERENCES muestreo(id) ON DELETE CASCADE,
    numero_fila     INT NOT NULL,
    codigo          VARCHAR(50),
    cliente         VARCHAR(200),
    saldo           NUMERIC(16,2),
    candidato_ia    BOOLEAN NOT NULL DEFAULT FALSE,
    seleccionado    BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_poblacion_elemento_muestreo ON poblacion_elemento(muestreo_id);
COMMENT ON TABLE poblacion_elemento IS 'Registros completos del Excel de población subido (vista previa + candidatos IA). Distinta de muestreo_elemento, que solo guarda la muestra final confirmada';

CREATE TABLE muestreo_elemento (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    muestreo_id         BIGINT NOT NULL REFERENCES muestreo(id) ON DELETE CASCADE,
    tipo                VARCHAR(20) NOT NULL
                            CHECK (tipo IN ('PARTIDA_ESPECIFICA', 'ALEATORIO')),
    numero_registro     INT,
    cliente             VARCHAR(200),
    saldo               NUMERIC(16,2)
);
CREATE INDEX idx_muestreo_elemento_muestreo ON muestreo_elemento(muestreo_id);

-- ============================================================================
-- MÓDULO 7: HALLAZGOS
-- ============================================================================

CREATE TABLE hallazgo (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id     BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    condicion       TEXT,
    criterio        TEXT,
    causa           TEXT,
    efecto          TEXT,
    recomendacion   TEXT,
    creado_por      BIGINT NOT NULL REFERENCES usuario(id),
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_hallazgo_proyecto ON hallazgo(proyecto_id);

-- ============================================================================
-- MÓDULO 8: MPA
-- ============================================================================

CREATE TABLE mpa (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    fase_id         BIGINT NOT NULL UNIQUE REFERENCES fase(id) ON DELETE CASCADE,
    bloqueado       BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_bloqueo   TIMESTAMPTZ,
    actualizado_en  TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON TABLE mpa IS 'Programas de auditoría y borrador/versión final del MPA se guardan como evidencia (contexto = programa_auditoria / mpa_borrador / mpa_final)';

-- ============================================================================
-- MÓDULO 9: DICCIONARIO
-- ============================================================================

CREATE TABLE diccionario_documento (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    categoria       VARCHAR(20) NOT NULL
                        CHECK (categoria IN ('DOCUMENTO', 'VIDEO')),
    nombre          VARCHAR(200) NOT NULL,
    descripcion     TEXT,
    url_storage     VARCHAR(500) NOT NULL,
    tipo_mime       VARCHAR(100),
    subido_por      BIGINT NOT NULL REFERENCES usuario(id),
    subido_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
COMMENT ON COLUMN diccionario_documento.categoria IS 'Tipo de render en el frontend (archivo descargable vs. reproductor de video), no clasificación de contenido -- esa nomenclatura específica va en descripcion. VIDEO siempre es un enlace externo, nunca se sube el archivo';
COMMENT ON COLUMN diccionario_documento.tipo_mime IS 'MIME real del archivo subido (solo DOCUMENTO); si es NULL (filas anteriores a esta columna), se deriva de la extensión del nombre como fallback';

-- ============================================================================
-- MÓDULO 10: TRAZABILIDAD
-- ============================================================================

CREATE TABLE auditoria_log (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT REFERENCES usuario(id),
    proyecto_id     BIGINT REFERENCES proyecto(id),
    accion          VARCHAR(100) NOT NULL,
    detalle         JSONB,
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_auditoria_log_proyecto ON auditoria_log(proyecto_id);
CREATE INDEX idx_auditoria_log_usuario ON auditoria_log(usuario_id);
CREATE INDEX idx_auditoria_log_detalle ON auditoria_log USING GIN (detalle);

-- ============================================================================
-- MÓDULO 11: NOTIFICACIONES
-- ============================================================================

CREATE TABLE notificacion (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT NOT NULL REFERENCES usuario(id),
    proyecto_id     BIGINT REFERENCES proyecto(id),
    fase_id         BIGINT REFERENCES fase(id),
    mensaje         VARCHAR(500) NOT NULL,
    leido           BOOLEAN NOT NULL DEFAULT FALSE,
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notificacion_usuario ON notificacion(usuario_id, leido);

-- ============================================================================
-- MÓDULO 12: RAG
-- ============================================================================

CREATE TABLE nia_fragmento (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    titulo          VARCHAR(200),
    contenido       TEXT NOT NULL,
    embedding       vector(384),
    nia_referencia  VARCHAR(50),
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_nia_fragmento_embedding ON nia_fragmento
    USING hnsw (embedding vector_cosine_ops);

CREATE TABLE rag_consulta_log (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT REFERENCES usuario(id),
    proyecto_id     BIGINT REFERENCES proyecto(id),
    tipo_consulta   VARCHAR(30)
                        CHECK (tipo_consulta IN ('SUGERENCIA_RIESGO', 'CANDIDATO_MUESTREO')),
    prompt          TEXT,
    respuesta       TEXT,
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_rag_consulta_log_proyecto ON rag_consulta_log(proyecto_id);

-- ============================================================================
-- MÓDULO 13: EVALUACIÓN ACADÉMICA
-- ============================================================================

CREATE TABLE evaluacion (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    proyecto_id     BIGINT NOT NULL REFERENCES proyecto(id) ON DELETE CASCADE,
    usuario_id      BIGINT NOT NULL REFERENCES usuario(id),
    evaluado_por    BIGINT NOT NULL REFERENCES usuario(id),
    nota            NUMERIC(5,2) CHECK (nota BETWEEN 0 AND 100),
    comentario      TEXT,
    creado_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (proyecto_id, usuario_id)
);
