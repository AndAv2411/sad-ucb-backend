# NEXT_STEPS — Estado del desarrollo del backend SAD-UCB

> **Propósito de este archivo.** Claude Code no recuerda sesiones anteriores. Este archivo es la memoria del proyecto entre sesiones: qué está hecho, qué sigue, y qué decisiones se tomaron sobre la marcha.
>
> **Actualízalo al final de cada sesión de trabajo**, antes de cerrar VS Code. Cuesta dos minutos y evita perder media hora reconstruyendo contexto la próxima vez.

---

## Estado actual

**Última actualización:** 1 de octubre de 2026
**Sprint activo:** Sprint 8 — Hardening, parte sin GCP (`Dockerfile` + CI + CORS) completada y confirmada en GitHub Actions; despliegue real a Cloud Run/GCS bloqueado hasta que exista la cuenta de GCP
**Mientras tanto:** desarrollo del frontend contra el backend actual (decisión del usuario, 2026-09-01) — puente de contexto en `PARA_FRONTEND_CLAUDE.md` (raíz de este repo) y `sad-ucb-frontend` ya creado como repo aparte, ahora reportando también correcciones puntuales encontradas probando contra el backend real (auto-bloqueo de SUPERADMIN, borrado de proyectos, bytes vs. caracteres en la contraseña, filtro `SIN_PERIODO`, bootstrap de rescate, privacidad de evaluaciones, 500 crudos en diccionario/evaluaciones, extensión de descarga, roles en cambio de miembro, cancelación de invitaciones, precisión de porcentajes en materialidad, longitud de estructura de propiedad, mensajes de error sin detalles internos, caché de membresía sin invalidar)
**Commits:** el último es `26ebecd`, con todo hasta la mañana del 1 de octubre (V35–V42 incluidas). V43 (B1 de las observaciones del Dr. Mendoza) va en el siguiente. Los números de migración y de tests están unas líneas más abajo, en la suite completa.

**Hecho el 1 de octubre.** Población del muestreo desde **CSV** (`CsvComoExcel`); una **revisión de entradas** con
~90 casos imposibles, que encontró un **path traversal** al subir archivos (`NombreArchivoSeguro` y la barrera en
`LocalFileStorageService`) y varios 500 por topes de columna; las **reglas de fechas** (`FechasRazonables`), los
**ciclos sin mayúsculas ni tildes** (`NombreComparable`) y el **tope de 5000** en los textos libres. Por la tarde, la
reunión con el **Dr. Mendoza** dejó trece observaciones; el plan en bloques B1–B8 está en el `NEXT_STEPS.md` del
frontend. **B1 hecho** (`V43`): enfoque de la auditoría en 2.1 y justificación del nivel de riesgo en 4.3. Detalle en
las notas del final.

**Hecho el 30 de septiembre — las observaciones de auditoría tras la presentación**, en seis lotes (detalle en las
notas del final): recordatorio del revisor; riesgo por ciclo, varias aserciones y resultado normalizado (`V35`); fase
5 reordenada en 5.1 Asuntos clave / 5.2 MPA / 5.3 Planificación detallada, con mapas de calor por ciclo en el borrador
(`V36`); rol `SOCIO` y tres firmas (`V37`); versiones de las evidencias (`V38`); y el muestreo aleatorio simple con
semilla, como IDEA, en lugar de la MUS de la NIA 530 (`V39`). La 5.1, que estaba pendiente de auditoría, quedó
definida el 1 de octubre (B7 del plan). Además,
**Continuar con Google** (`V40`), sin límite de dominio, y el estado **`EN_PROCESO`** de las sub-fases (`V41`).

**Hecho el 22 de septiembre — cuatro pedidos del usuario, en la misma sesión:**

1. **El muestreo, según la NIA 530.** El cuestionario mezclaba dos muestreos distintos y un factor
   de confiabilidad que el auditor tecleaba a mano; ahora se deriva del riesgo valorado en 4.3
   (`ModeloMuestreoMum`, migraciones `V26`/`V27`). Detalle en las notas del final.
2. **Aviso de fases anteriores sin empezar, antes de subir el MPA.** Advertencia, no bloqueo —
   `AdvertenciaFasesPrevias` en `GET /fases/{id}/mpa`.
3. **Los rangos de fecha no dejan elegir un intervalo inválido.** Frontend: los calendarios se
   limitan entre sí. Backend: la sub-fase 2.2 no validaba ninguna de sus cinco fechas y ahora sí
   (`TiempoRecursoService`).
4. **Borrado de evidencias: solo quien la subió, y lógico, no físico.** Cualquier miembro del
   proyecto podía borrar lo que hubiera subido otro; ahora exige autoría
   (`ProyectoSecurity.esAutorDeEvidencia`), el borrado marca `eliminado_en`/`eliminado_por` sin
   tocar el archivo (`V28`), y queda en la bitácora (`EVIDENCIA_ELIMINADA`, con `proyectoId`
   completo). Los cuatro, verificados en vivo contra el backend de desarrollo, no solo con tests.

**Hecho el 20 de septiembre — el administrador del sistema.** Las cuatro partes del plan, implementadas y verificadas contra el backend y el navegador reales:

1. **`SUPERADMIN` → `ADMINISTRADOR`** (migración `V21`: soltar el `CHECK` de `usuario.rol_sistema`, `UPDATE`, recrearlo con nombre explícito `chk_usuario_rol_sistema`). Los 4 administradores de la base de desarrollo migraron sin perder nada. El frontend fue en el mismo paso: la autoridad de Spring se deriva del nombre del enum (`"ROLE_" + rolSistema.name()`), así que un token emitido antes da 403 hasta volver a entrar.
2. **Separación de funciones.** El pase libre de `ProyectoSecurity` pasó a ser de **solo lectura**: se concede únicamente en peticiones GET/HEAD, resuelto en un único método (`bypassDeLectura`) para que cubra también los endpoints futuros. Única excepción, escrita a la vista en el `@PreAuthorize` del endpoint: `DELETE /proyectos/{id}`.
3. **Bitácora.** `AuditoriaService` registra el alta, el cambio de rol, la suspensión y la reactivación de usuarios; `GET /auditoria` la expone paginada y filtrable (por autor —texto parcial sobre nombre o correo—, `soloAdministradores`, acción, proyecto y rango de fechas); y cuando la acción recae sobre un **administrador**, los demás administradores activos reciben una notificación.
4. **Documentación y tesis** al día, incluida la limitación declarada de AU-9.

**Suite completa: 563 tests, 0 fallos** (2026-10-04). La migración más alta aplicada es **V46**; la próxima libre es **V47**.

Ver "Notas de la última sesión". El PDF del perfil de tesis está en la raíz, ignorado por git (`.gitignore`): queda disponible para consultarlo sin subirlo. Deuda técnica de código: **completamente cerrada** salvo el ítem anotado el 2026-09-03 (pruebas unitarias del backend — ya tiene un primer precedente real, `AdminBootstrapRunnerTest`, ver "Deuda técnica y pendientes"; no depende de IA/GCP, queda para cuando se decida seguir). Los mockups viven en un canvas de diseño publicado aparte (no hay archivo local en este repo). `mvnw` ya quedó con el bit ejecutable commiteado en git (`1483cef`) — cerrado.

### Completado

- [x] Diseño de base de datos final (28 tablas), validado contra PostgreSQL real
- [x] Documentación de contexto (`HANDOFF.md`) en el repositorio
- [x] Proyecto base generado con Spring Initializr
  - Spring Boot 4.1.0, Java 21, Maven
  - Group: `bo.edu.ucb.saducb` / Artifact: `backend`
  - Dependencias: Web, Data JPA, PostgreSQL Driver, Security, Validation, Flyway, Lombok, DevTools, Testcontainers, Actuator
  - Dependencias manuales agregadas: springdoc 3.1.0, JJWT 0.12.6, google-cloud-storage, poi-ooxml, caffeine
- [x] `mvn clean install` compila sin errores
- [x] `mvn test` pasa (test `contextLoads` de Initializr, con Docker corriendo)
- [x] Docker Desktop instalado y funcionando
- [x] **Sprint 0 completo:**
  - [x] `src/main/resources/db/migration/V1__baseline.sql` — copia verbatim de `sad_ucb_postgresql.sql`
  - [x] `docker-compose.yml` con `pgvector/pgvector:pg18` (servicio `db`, DB `sad_ucb`, user/pass `postgres`/`postgres`)
  - [x] `application.yaml` con `ddl-auto: validate` común a todos los perfiles
  - [x] `application-dev.yaml` con datasource hacia el Postgres local de Docker Compose
  - [x] `TestcontainersConfiguration` actualizado a `pgvector/pgvector:pg18`
  - [x] `mvn test` pasa aplicando `V1__baseline` vía Testcontainers
  - [x] `mvn spring-boot:run -Dspring-boot.run.profiles=dev` levanta la app, Flyway aplica el baseline contra la base de Docker Compose, y `/actuator/health` responde `UP`
  - [x] Verificado con `docker compose exec db psql -U postgres -d sad_ucb -c "\dt"` — 28 tablas listadas
- [x] **Sprint 1 completo (Seguridad):**
  - [x] Entidades `Usuario`, `TokenRevocado` (`modules/seguridad/entity/`) mapeadas 1:1 al baseline
  - [x] `JwtService` (JJWT 0.12.6, HS256, access + refresh con rotación), `JwtAuthenticationFilter`, `CustomUserDetails`
  - [x] `SecurityConfig`: stateless, `hasRole("SUPERADMIN")` en `/api/v1/usuarios/**`, `AccessDeniedHandler` y `authenticationEntryPoint` con cuerpo `ProblemDetail`-like
  - [x] `AuthController`: `/api/v1/auth/register|login|logout|refresh|me`
  - [x] `UsuarioController`: CRUD `/api/v1/usuarios` (solo SUPERADMIN), `PagedModel` para el listado, borrado lógico
  - [x] `AdminBootstrapRunner` (`@Profile("dev")`): siembra el primer SUPERADMIN si no existe ninguno (`admin@ucb.edu.bo` / `admin123` por defecto, override por env vars)
  - [x] `GlobalExceptionHandler` con `ProblemDetail` (RFC 7807) para validación, credenciales inválidas, token inválido, usuario no encontrado, email duplicado
  - [x] 11 tests de integración (`AuthControllerTest`, `UsuarioControllerTest`, vía MockMvc + Testcontainers) — cubren registro/login, password incorrecta, `/me` con y sin token, logout revoca el token, rotación y reuso de refresh token, `/usuarios` 403 vs 200 por rol, borrado lógico bloquea login futuro
  - [x] Verificación manual completa con `curl` contra los 9 endpoints, con la app corriendo en `dev` contra Docker Compose
  - [x] `OpenApiConfig.java` (nuevo): título/descripción de la API + `@SecurityScheme("bearerAuth")` para el botón "Authorize" de Swagger UI
  - [x] `@Tag`, `@Operation(summary, description)` en `AuthController`/`UsuarioController`, y `@SecurityRequirement(name = "bearerAuth")` solo en los endpoints que sí requieren token — verificado contra `/v3/api-docs` que cada uno de los 9 endpoints tiene su `summary` y el `security` correcto
- [x] **Sprint 2 completo (Proyectos y RBAC dinámico):**
  - [x] Entidades `Proyecto`, `ProyectoMiembro`, `Fase`, `Notificacion` mapeadas 1:1 al baseline; enums `Moneda`, `EstadoProyecto`, `RolProyecto` (con `esRevisor()`/`esOperativo()`), `EstadoFase`
  - [x] `FaseCatalogo`: catálogo fijo de las 10 sub-fases (código/nombre/fase padre/orden) usado para el seeding y para los nombres de fase padre en el índice
  - [x] `ProyectoService.crear(...)` transaccional: guarda el proyecto, agrega al creador como miembro con el rol que elige (`rolCreador`), agrega el resto de miembros del request, siembra las 10 fases — todo o nada
  - [x] `ProyectoMembresiaCache` (`@Cacheable`, Caffeine TTL 60s) + `ProyectoSecurity` (`esMiembro`/`esRevisor`/`esOperativo`, con bypass total para SUPERADMIN) — separados en dos beans a propósito para que el caché funcione (evita el problema clásico de auto-invocación en Spring)
  - [x] `@EnableMethodSecurity` habilitado en `SecurityConfig` para que `@PreAuthorize` funcione
  - [x] `ProyectoController`: CRUD de `/api/v1/proyectos`, gestión de miembros (agregar/cambiar rol/quitar), índice de fases con progreso % (placeholder, ver deuda técnica), borrado físico restringido a `esRevisor`
  - [x] `DashboardController`: proyectos recientes + contadores por estado (sobre el total de proyectos del usuario, no solo los recientes) + notificaciones no leídas, siempre autoscoped al usuario del token
  - [x] Dependencia nueva: `spring-boot-starter-cache` (faltaba para que `CaffeineCacheManager` resolviera — Caffeine solo no alcanza)
  - [x] `GlobalExceptionHandler` extendido: `ProyectoNoEncontradoException`, `MiembroYaExisteException`, `MiembroNoEncontradoException`, `FechasInvalidasException`
  - [x] 10 tests de integración nuevos (`ProyectoControllerTest`, `DashboardControllerTest`) — seeding de fases, no-miembro→403, cualquier rol de miembro puede editar, SUPERADMIN accede sin ser miembro, listado filtrado por membresía, miembro duplicado→409, cambio de rol, borrado de proyecto solo revisor, fechas inválidas→400, dashboard con contadores exactos
  - [x] Documentación OpenAPI de los 11 endpoints nuevos (mismo patrón que Sprint 1)
  - [x] Verificación manual completa con `curl` contra la app real — sin sorpresas esta vez, pero se confirmó explícitamente que el 403 de `@PreAuthorize` pasa por `GlobalExceptionHandler` (trae `"instance"` en el `ProblemDetail`), distinto del 403 a nivel de filtro HTTP del Sprint 1
- [x] **Sprint 3 completo (Motor de flujo):**
  - [x] Máquina de estados de `Fase` completa: `preparar` (`NULL`/`OBSERVADO`→`PREPARADO`, operativo), `aprobar` (`PREPARADO`→`APROBADO`, revisor, **terminal**), `observar` (`PREPARADO`→`OBSERVADO`, revisor, comentario obligatorio) — cualquier otra transición → 409 (`TransicionInvalidaException`)
  - [x] **Sin desbloqueo secuencial** (decisión confirmada del usuario, se aparta de `HANDOFF.md` §6 regla 5): cualquier operativo puede preparar cualquier sub-fase en cualquier momento; `orden` queda solo para el frontend
  - [x] `FaseHistorial` (append-only) — una fila por transición, con estado anterior/nuevo, comentario y usuario
  - [x] `ProyectoSecurity` extendido con `esMiembroDeFase`/`esRevisorDeFase`/`esOperativoDeFase`, que resuelven `proyectoId` a partir de `faseId` (tal como anticipaba `HANDOFF.md` §5)
  - [x] Notificaciones reales: `preparar` notifica a los revisores del proyecto, `aprobar`/`observar` notifican a los operativos. Se agregaron `GET /notificaciones` y `PATCH /notificaciones/{id}/leer` (no estaban en el DoD original, pero sin ellos las notificaciones serían de escritura-only)
  - [x] `proyecto.estado` se recalcula tras cada transición con la fórmula sugerida de `HANDOFF.md` §6 (placeholder, a confirmar con el tutor)
  - [x] `auditoria_log` vía AOP: `common/audit/` con `@Auditable`, `AuditoriaLogAspect` (`@AfterReturning`), `TieneProyectoId` — genérico y reusable para módulos futuros, no específico de `fase`. `detalle` se arma a mano como JSON simple desde los parámetros del método (se evitó depender de Jackson a propósito)
  - [x] `FaseService.validarNoAprobada(faseId)` — método preparado para que Sprint 4 bloquee escritura de contenido sobre una fase `APROBADO`; nadie lo llama todavía
  - [x] Dependencia nueva: `spring-boot-starter-aspectj` (no `spring-boot-starter-aop` — ese artifact ya no existe en Boot 4.1, se renombró)
  - [x] Columna `auditoria_log.detalle` (jsonb) mapeada con `@JdbcTypeCode(SqlTypes.JSON)` de Hibernate sobre un campo `String` — funcionó sin ajustes
  - [x] 13 tests de integración nuevos (`FaseControllerTest`) — las 3 transiciones válidas e inválidas, sin desbloqueo secuencial, `APROBADO` terminal, historial, recalculo de `proyecto.estado` (incluye aprobar las 10 fases → `TERMINADO`), notificaciones generadas y marcadas como leídas, `auditoria_log` con filas reales
  - [x] Documentación OpenAPI de los 7 endpoints nuevos
  - [x] Verificación manual completa con `curl` contra la app real, incluida inspección directa de `auditoria_log` por `psql` (no tiene endpoint de lectura) — confirmó que los nombres de parámetros se capturan bien (no `arg0`/`arg1`)
- [x] **Sprint 4 completo (Contenido de fases 1 y 2 + evidencias):**
  - [x] Los 4 formularios (`entorno_externo`+competidores, `naturaleza_entidad`, `alcance_objetivo`+equipo del encargo, `tiempo_recurso`+sucursales/entregables) con `PUT` de reemplazo completo de listas hijas (borrar e insertar en la misma transacción)
  - [x] `GET` antes de la primera vez devuelve `200` con campos en `null` (no `404`) — estas 4 tablas no se siembran junto con `fase`, nacen recién en el primer `PUT`
  - [x] Cada `PUT` de contenido y cada subida/borrado de evidencia ligada a una fase llama `FaseService.validarNoAprobada(faseId)` (el método que quedó listo sin usar desde Sprint 3) — `409` si la fase está `APROBADO`
  - [x] `@Version` de Hibernate sobre la columna `actualizado_en` (`OffsetDateTime`) de las 4 entidades de contenido — bloqueo optimista real sin agregar ninguna columna al esquema; verificado con un test que fuerza el conflicto de verdad (`OptimisticLockingFailureException` → `409`)
  - [x] Módulo `evidencia`: `StorageService` (interfaz) con dos implementaciones — `LocalFileStorageService` (activa, guarda en disco) y `GcsStorageService` (código real y completo, inactiva — no hay credenciales de GCP todavía). Se cambia con `sad-ucb.storage.tipo` en `application.yaml`, sin tocar nada más cuando haya credenciales
  - [x] `POST /evidencias` valida MIME (whitelist) y tamaño (25MB configurable) antes de subir; ruta de objeto `proyecto/{id}/fase/{codigo}/{uuid}-{nombre}` tal como pide `HANDOFF.md` §13
  - [x] `ContexoEvidenciaConverter`: el `CHECK` de `evidencia.contexto` usa minúsculas (`cuestionario_ci`...), inconsistente con el resto del esquema (mayúsculas) — se resolvió con un `AttributeConverter` chico en vez de romper la convención de nombres de enum del resto del código
  - [x] `ProyectoSecurity.esMiembroDeEvidencia` — mismo patrón que `esMiembroDeFase`, resolviendo `proyectoId` desde la evidencia
  - [x] `GlobalExceptionHandler` extendido: `OptimisticLockingFailureException`→409, `EntregableDuplicadoException`→400, `ArchivoNoEncontradoException`/`EvidenciaNoEncontradaException`→404, `ArchivoInvalidoException`/`MaxUploadSizeExceededException`→400
  - [x] Dependencia nueva: ninguna — `google-cloud-storage` ya estaba desde Sprint 0, sin usar hasta ahora
  - [x] 14 tests de integración nuevos (`ConocimientoControllerTest`, `AlcanceControllerTest`, `EvidenciaControllerTest`) — formularios vacíos, reemplazo de listas hijas, entregable duplicado→400, bloqueo optimista real, contenido bloqueado en fase aprobada, subida/descarga/borrado de archivos reales (incluido un archivo de ~25MB para el límite de tamaño), MIME no permitido→400, no-miembro→403
  - [x] Documentación OpenAPI de los 12 endpoints nuevos
  - [x] Verificación manual completa con `curl` contra la app real: formulario con competidores, subida/descarga/borrado de un archivo real verificando el disco local directamente, MIME rechazado, y el bloqueo de contenido en fase aprobada probado con un revisor real (no solo con el mismo usuario operativo, que da 403 al intentar aprobar su propia fase)
- [x] **Sprint 5 completo (Materialidad, matriz de riesgos y mapa de calor, sin IA):**
  - [x] Módulo `riesgo` (`materialidad` upsert 1:1 con `fase_id`, dos pasos global+desempeño; `riesgo` primer CRUD real del proyecto) — fórmulas confirmadas con dos documentos reales de la cátedra (un Excel de materialidad y un `.xlsm` de evaluación de riesgos)
  - [x] `riesgo.puntuacion` — primera columna `GENERATED ALWAYS` de Postgres mapeada en el proyecto, con `@Generated` de Hibernate; verificada con un test dedicado
  - [x] `GET /fases/{id}/riesgos/mapa-calor` — 25 celdas (grilla 5×5), sin bandas de color calculadas en el backend (decisión del usuario, no hay norma que las defina)
  - [x] Migraciones nuevas `V2__evidencia_contexto_materialidad.sql` y `V3__materialidad_desempeno.sql`, ambas aditivas — primeras después de `V1__baseline.sql`
  - [x] `riesgo` sin `@Version` (el esquema base no tiene columna de versión ahí) — aceptado como limitación conocida, ver deuda técnica
  - [x] 13 tests de integración nuevos, 61/61 pasando en total
  - [x] Verificación manual completa con `curl` contra la app real: ejemplo numérico del Excel reproducido de punta a punta, CRUD de riesgos + mapa de calor, 409 sobre fase aprobada
- [x] **Sprint 6 completo (Muestreo de auditoría, sin IA):**
  - [x] Módulo `muestreo` nuevo (`Muestreo` upsert 1:1 con `fase_id`, `PoblacionElemento`, `MuestreoElemento`) — fórmula de muestreo de unidades monetarias (MUM) confirmada con tres Excel reales de la cátedra, ver decisiones
  - [x] `PoblacionExcelParser` (POI, sin acceso a BD): vista previa cruda de las primeras ~15 filas sin persistir nada, y parseo real con mapeo de fila-encabezado + columnas indicadas por el usuario (los Excel de población reales no tienen layout fijo — visto literalmente en el Excel de BEBA, columnas no contiguas)
  - [x] `POST /fases/{id}/muestreo/poblacion` guarda también el Excel original como evidencia (`ContextoEvidencia.POBLACION_MUESTREO`, ya existía en el baseline) además de parsear las filas — reutiliza `EvidenciaService` del Sprint 4 tal cual
  - [x] `ejecutar`: calcula intervalo (`materialidad_ejecucion / factor_confianza`) y tamaño de muestra (`CEILING((valor_monetario_poblacion − Σ partidas específicas) / intervalo)`), y corre la selección sistemática por intervalo monetario (arranque aleatorio + recorrido acumulado de la población) — primer algoritmo de selección aleatoria real del proyecto
  - [x] `confirmar` — decisión confirmada del usuario: solo valida que `ejecutar` ya corrió, **no** cambia `fase.estado` (para no atarse a la máquina de estados antes de que exista la IA que podría cambiar las partidas específicas más adelante)
  - [x] `GlobalExceptionHandler` extendido: `MuestreoNoEncontradoException`→404, `MuestreoConfiguracionInvalidaException`→400 (config incompleta, factor no numérico, población vacía, confirmar sin ejecutar)
  - [x] 14 tests de integración nuevos (`MuestreoControllerTest`) — incluye un `.xlsx` armado en memoria con POI imitando el layout no contiguo real, cálculo determinístico de intervalo/tamaño verificado a mano, y la deduplicación de un elemento cuyo saldo cubre varias posiciones de muestreo (comportamiento correcto de MUM, no un bug) — 75/75 tests pasando en total
  - [x] Documentación OpenAPI de los 8 endpoints nuevos
  - [x] Verificación manual completa con `curl` contra la app real: flujo de punta a punta (vista previa → mapeo → importar → marcar partida específica → configurar cuestionario → ejecutar → resultado → confirmar) con un Excel real generado con POI, números confirmados contra el cálculo a mano, evidencia y estado de fase verificados directamente
- [x] **Sprint 7A completo (Hallazgos, diccionario, evaluación y MPA sin .docx):**
  - [x] División del Sprint 7 en 7A (todo lo que no depende de la plantilla del MPA) y 7B (generación real del `.docx`, pendiente de esa plantilla) — decisión del usuario para no perder tiempo de desarrollo esperando un solo documento
  - [x] `hallazgo`: CRUD real proyecto-scoped (`esMiembro` para crear/editar/borrar), mismo molde que `riesgo` pero un hop más corto (FK directa a `proyecto_id`, sin fase de por medio) — `ProyectoSecurity.esMiembroDeHallazgo` nuevo
  - [x] `diccionario`: `categoria` rediseñada de 3 valores a 2 (`DOCUMENTO`/`VIDEO`, tipo de render en vez de clasificación de contenido) + columna `descripcion` nueva. `VIDEO` es siempre un enlace externo (YouTube/Drive/Vimeo, nunca se sube el archivo — evita el problema de tamaño); `DOCUMENTO` sí sube el archivo real vía `StorageService` directo (sin pasar por `evidencia`, que no admite filas sin proyecto). Lectura abierta a cualquier autenticado, escritura solo SUPERADMIN (`@PreAuthorize("hasRole('SUPERADMIN')")` por endpoint, no un matcher de `SecurityConfig`, porque el GET debe quedar abierto)
  - [x] `evaluacion`: nota de un revisor del proyecto (`esRevisor`) sobre un miembro, escala 0-100, upsert por `(proyecto_id, usuario_id)` — recalificar actualiza en vez de duplicar
  - [x] `mpa`: estado (`GET`) + subida de versión final (marca `bloqueado=true` automático) + subida de programas de auditoría (no toca `bloqueado`) — reutilizan `EvidenciaService` del Sprint 4. La generación del borrador `.docx` (`GET /fases/{id}/mpa/borrador`) queda explícitamente **fuera** de este sprint, para 7B
  - [x] Migraciones nuevas: `V4__diccionario_documento_simplificado.sql` (categoría 3→2 valores + columna `descripcion`), `V5__evaluacion_nota_check.sql` (amplía `nota` de `NUMERIC(4,2)` a `NUMERIC(5,2)` — el tipo original no llegaba a representar 100.00 exacto — y agrega el `CHECK (nota BETWEEN 0 AND 100)`)
  - [x] `GlobalExceptionHandler` extendido: `HallazgoNoEncontradoException`→404, `DiccionarioDocumentoNoEncontradoException`→404
  - [x] 22 tests de integración nuevos (`HallazgoControllerTest`, `DiccionarioControllerTest`, `EvaluacionControllerTest`, `MpaControllerTest`) — 97/97 pasando en total
  - [x] Documentación OpenAPI de los 12 endpoints nuevos
  - [x] Verificación manual completa con `curl` contra la app real: documento real subido y descargado byte a byte, video con enlace externo, usuario normal no puede escribir en el diccionario, hallazgo creado por un miembro cualquiera, evaluación con nota 100 exacta aceptada y 150 rechazada, MPA final bloquea automático mientras que el programa de auditoría no
- [x] **Adenda post-7A: Ciclos de auditoría** — catálogo `ciclo_auditoria` por proyecto (módulo nuevo `ciclo`) + `evidencia.ciclo_id` opcional (`ON DELETE SET NULL`), para emparejar cuestionarios (3.1) y flujogramas (3.2) del mismo ciclo de negocio sin obligar a que ambos existan. Migración `V6__ciclo_auditoria.sql`
- [x] **Deuda técnica cerrada (misma sesión, sin bloqueo externo)**: bloqueo optimista en `riesgo` (migración `V7`), columna de MIME real en `diccionario_documento` (migración `V8`), validación de `pom.xml` contra Maven Central (sin cambios de código, solo confirmación)
- [x] **Sprint 7B completo (Generación del borrador del MPA en `.docx`):** `GET /fases/{id}/mpa/borrador` compila datos de fases anteriores en un `.docx` generado con Apache POI XWPF (sin plantilla subida — se construye programáticamente). Detalle completo abajo en "Notas de la última sesión"
- [x] **Sprint 8 (Hardening), parte sin GCP:** `Dockerfile` multi-stage + `.dockerignore`, `.github/workflows/ci.yaml` (job `test` + `docker-build-smoke-test` real), y CORS (`sad-ucb.cors.allowed-origins`, antes inexistente). Confirmado corriendo en GitHub Actions de verdad, ambos jobs en verde. El bit ejecutable de `mvnw` (ver deuda técnica) quedó commiteado de verdad en `1483cef`, al cuarto intento
- [x] **Adenda post-7B: Anexo de flujogramas en el MPA** — se evaluó incrustar las imágenes de los flujogramas (3.2) directo en el `.docx` generado (práctica real de auditoría, confirmada por el usuario en una reunión), pero se descartó por complejidad (solo viable para PNG/JPEG con Apache POI, no para PDF/Word sin rasterizar). En su lugar, `MpaBorradorGenerator` agrega un apartado sin numerar "Anexo: Flujogramas de ciclos de negocio" con un checklist (`☐ archivo.png (ciclo: Ventas)`) para que el usuario pegue/adjunte las imágenes a mano. `MpaBorradorDatos.cantidadFlujogramas` (solo conteo) se reemplazó por `List<FlujogramaAnexo>` (nombre + ciclo, resuelto vía `CicloAuditoriaRepository`). Tests actualizados en `MpaControllerTest`, 111/111 pasando. Verificado manual con `curl`: un flujograma con ciclo y otro sin ciclo, ambos aparecen correctamente en el anexo
- [x] **Adenda post-7B (2): Anexo del mapa de calor en el MPA** — mismo patrón, aplicado a la sección "6. Valoración del riesgo": se activó `ContextoEvidencia.ANALISIS_RIESGO` (existía sin usar desde el baseline) para que el frontend suba ahí la imagen exportada del mapa de calor de riesgos, y `MpaBorradorGenerator.valoracionDeRiesgo()` agrega el apartado "Anexo: Mapa de calor de riesgos" (sin ciclo, a diferencia de flujogramas — el análisis de riesgo no se organiza por ciclo de negocio). `MpaBorradorDatos` gana `List<String> mapasCalorAnexo`. Tests actualizados en `MpaControllerTest`, 111/111 pasando. Verificado manual con `curl`
- [x] **Sistema de invitaciones a proyecto + guard del último miembro** — módulo nuevo `invitacion` (`InvitacionProyecto`, migración `V9__invitacion_proyecto.sql` con `UNIQUE` parcial para no duplicar invitaciones pendientes, `POST/GET /proyectos/{id}/invitaciones`, `GET /invitaciones` propias autoscoped, `POST /invitaciones/{id}/aceptar|rechazar`), `ProyectoSecurity.esInvitado` nuevo, 5 excepciones nuevas. Reemplaza el agregado directo por `usuarioId` (que sigue existiendo) como camino recomendado, porque `GET /usuarios` es SUPERADMIN-only. `ProyectoService.eliminarMiembro` ahora rechaza con 409 si es el último miembro del proyecto — ese mismo endpoint es "salir del proyecto", sin necesidad de uno nuevo. 122/122 tests pasando (10 en `InvitacionControllerTest` + 1 del guard en `ProyectoControllerTest`), verificado con `mvn clean test` desde cero y manualmente con `curl` (flujo completo invitar→notificar→aceptar→membresía, y el guard bloqueando al último miembro)

### En curso

Sprint 8 (Hardening) dividido en dos tandas por decisión del usuario (2026-09-01, ver tabla de decisiones): la parte que no depende de GCP (`Dockerfile` + CI + CORS) ya está resuelta y verificada en GitHub Actions. Falta el despliegue real a Cloud Run + GCS, bloqueado hasta que exista la cuenta de GCP (cotización/pago sin resolver). Mientras tanto, el plan es desarrollar el frontend contra lo que ya existe (`PARA_FRONTEND_CLAUDE.md` como puente de contexto). El Sprint 9 (IA) sigue pendiente y sin fecha, después del 8 por la decisión de resecuenciamiento del 2026-08-25.

---

## Sprint 7B — completado (referencia histórica)

**Objetivo:** `GET /fases/{id}/mpa/borrador` — la única pieza que quedó fuera del Sprint 7A. El bloqueo original ("falta la plantilla real del `.docx`") se resolvió analizando dos MPA reales que el usuario proporcionó, en vez de esperar una plantilla en blanco con marcadores.

### Decisiones confirmadas con el usuario durante este sprint

- **No hace falta una plantilla subida con marcadores**: Apache POI XWPF (ya elegido desde el 19 de agosto) construye el `.docx` programáticamente en Java, sección por sección — la estructura que salió de analizar los dos ejemplos reales *es* el diseño, no un archivo aparte.
- **Estructura del documento**: mapeada sección por sección contra los ejemplos — antecedentes, objetivos, alcance, equipo, presupuesto de tiempo, informes a emitir, materialidad y valoración del riesgo se compilan automático desde datos ya cargados; origen de la auditoría, metodología, normas aplicables y honorarios quedan como subtítulo sugerido vacío (`[Completar]`) para llenar en Word.
- **Equipo de trabajo**: se compila de `equipo_encargo` (fase 2.1, texto libre) + una nota fija de revisión — se descartó comparar automáticamente contra `proyecto_miembro` (el roster real de RBAC) porque no hay una clave confiable para emparejar nombres libres contra usuarios del sistema. Sí se sugirió como mejora de frontend (no de este sprint) precargar `equipo_encargo` con los datos de `proyecto_miembro` como valores iniciales editables.
- **Sin persistencia**: cada `GET` genera el `.docx` al vuelo con los datos más recientes, no se guarda como `evidencia` (aunque el `CHECK` de `evidencia.contexto` ya tenía `'mpa_borrador'` reservado desde el baseline) — evita acumular archivos viejos cada vez que el usuario lo descarga para revisar avances.
- **Placeholders, no errores**: donde falte un dato de una fase que aún no se llenó, se imprime `(pendiente)` en itálica gris en vez de fallar — confirmado con un test dedicado que genera el borrador sobre un proyecto recién creado, sin nada cargado.

### Definition of done

- [x] `MpaBorradorGenerator` (`@Component`, sin acceso a BD, mismo espíritu que `PoblacionExcelParser`): arma el `.docx` con `XWPFDocument`/`XWPFTable` a partir de un record `MpaBorradorDatos`
- [x] `MpaBorradorService`: junta los datos de cada fase (`entorno_externo`, `naturaleza_entidad`, `alcance_objetivo`+`equipo_encargo`, `tiempo_recurso`+sucursales+entregables, `materialidad`, `riesgo`, conteo de evidencia de cuestionarios/flujogramas) resolviendo el `faseId` de cada una vía `FaseCatalogo`
- [x] `GET /fases/{id}/mpa/borrador` en `MpaController`, mismo guard (`esMiembroDeFase`) que el resto del módulo — devuelve el `.docx` con los headers correctos (`Content-Type` de Word, `Content-Disposition: attachment`)
- [x] 2 tests de integración nuevos (`MpaControllerTest`) — con datos previos reales (parsea el `.docx` de vuelta con `XWPFWordExtractor` y verifica que los valores compilados aparecen) y sin ningún dato previo (confirma que no explota, solo placeholders) — 109/109 pasando en total
- [x] Verificación manual con `curl` contra la app real: proyecto sin datos → `.docx` válido con placeholders en todas las secciones; mismo proyecto con antecedentes/equipo/materialidad/riesgo cargados → los valores reales aparecen compilados en las secciones correspondientes, con un ajuste hecho en el camino (la fila de materialidad con rango no llenado mostraba texto vacío en vez de `(pendiente)`, corregido y reverificado)
- [x] Commit hecho: `MPA` (commit `a48c6d4`) — incluye también los dos MPA reales de referencia (`0202_2021_estrategia_global_plan.pdf`, `0203_5-plan-de-auditoria-financiera.docx`)

---

## Sprint 7A — completado (referencia histórica)

**Objetivo:** todo el Sprint 7 (MPA y cierre) que no depende de la plantilla del `.docx`: `hallazgo`, `diccionario`, `evaluacion`, y la parte de `mpa` que no genera el borrador (estado, subida de final, subida de programas de auditoría).

### Decisiones confirmadas con el usuario durante este sprint

- El Sprint 7 se dividió en 7A (esto) y 7B (generación del `.docx`, después) — la plantilla con marcadores todavía no llegó, y el usuario prefirió no perder tiempo de desarrollo esperando un solo documento.
- **Evaluación**: puede calificar un revisor del proyecto (`esRevisor`), no un rol de "docente" separado — no existe en el esquema (solo SUPERADMIN/USUARIO a nivel sistema, GERENTE/SUPERVISOR/SENIOR/JUNIOR a nivel proyecto).
- **Hallazgos**: cualquier miembro del proyecto puede crear/editar/borrar (`esMiembro`), mismo criterio que el resto del contenido desde el Sprint 2.
- **`mpa.bloqueado`**: se marca automático al subir el MPA final, sin endpoint separado para bloquear.
- **Diccionario — categoría VIDEO = enlace externo** (YouTube/Drive/Vimeo), nunca se sube el archivo. Evita el problema de tamaño (los videos educativos superan fácil los 25MB del límite global de subida) sin necesitar un límite especial. `DOCUMENTO` sí sube el archivo real.
- **Diccionario — rediseño de `categoria`**: de 3 valores (`PLANTILLA`/`NORMATIVA`/`VIDEO`) a 2 (`DOCUMENTO`/`VIDEO`, tipo de render en vez de clasificación de contenido), más columna `descripcion` nueva para la nomenclatura específica — evita tener que agregar una categoría nueva cada vez que aparezca un tipo de documento distinto.
- **Conflicto real encontrado en el esquema**: `evaluacion.nota` era `NUMERIC(4,2)` (máximo 99.99) pero la escala acordada es 0-100. Se amplió a `NUMERIC(5,2)` vía migración para poder representar el 100 exacto — confirmado con el usuario antes de escribirla, mismo precedente que los cambios de `CHECK` de sprints anteriores.

### Definition of done

- [x] `GET/POST /proyectos/{id}/hallazgos`, `PUT/DELETE /hallazgos/{id}` — CRUD real, `esMiembro`/`esMiembroDeHallazgo`
- [x] `GET /diccionario` (abierto), `POST/DELETE /diccionario` (solo SUPERADMIN), `GET /diccionario/{id}/download` (solo DOCUMENTO)
- [x] `GET/POST /proyectos/{id}/evaluaciones` — `esMiembro`/`esRevisor`, upsert por `(proyecto_id, usuario_id)`, escala 0-100
- [x] `GET /fases/{id}/mpa`, `POST /fases/{id}/mpa/final` (bloquea automático)
- [x] Migraciones `V4__diccionario_documento_simplificado.sql` y `V5__evaluacion_nota_check.sql`, ambas aditivas
- [x] **Adenda:** fase padre 5 dividida en `5.1` (Programas de auditoría, solo subida vía `POST /evidencias` genérico, sin envoltorio) y `5.2` (Elaboración del MPA) — se sacó `POST /fases/{id}/programas-auditoria` de `mpa` por quedar redundante. `FaseCatalogo.java` pasa de 10 a 11 sub-fases, sin migración (catálogo en Java, no en el esquema)
- [x] 22 tests de integración nuevos (96/96 tras sacar el test del endpoint eliminado en la adenda, sin sumar tests nuevos ahí)
- [x] Verificación manual con `curl` contra la app real: documento real + video con enlace externo, evaluación con nota 100 exacta, MPA final bloquea automático, y (adenda) programa de auditoría subido directo a 5.1 sin pasar por `mpa`
- [x] Commit hecho: `hallazgos, diccionario, evaluacion, mpa y division de la fase 5` (commit `9b71290`)

---

## Sprint 6 — completado (referencia histórica)

**Objetivo:** flujo completo de muestreo de auditoría (fase 4.2): carga de población vía Excel, cuestionario de configuración, cálculo de intervalo/tamaño (MUM), selección sistemática, resultado y confirmación. Sin candidatos por IA (resecuenciada a un sprint final dedicado).

### Decisiones confirmadas con el usuario durante este sprint

- Tres Excel reales de auditoría (dos casos prácticos completos de MUM — SOBOCE y BEBA — y un ejemplo genérico de ranking aleatorio) resolvieron `HANDOFF.md` §14.1 sin necesidad de esperar al Dr. Mendoza: `intervalo = materialidad_ejecucion / factor_confianza`, `tamaño = CEILING((valor_monetario_poblacion − Σ partidas específicas) / intervalo)` — confirmado por dos casos independientes, coincide con lo que el propio mockup de `HANDOFF.md` ya sospechaba.
- Selección de los elementos aleatorios: **sistemático por intervalo monetario** (técnica estándar de MUM), no el "ranking con `RAND()`" que mostraba el tercer Excel (esa es una técnica de muestreo aleatorio simple, de otra parte del curso, no específica a MUM).
- Los Excel de población reales no tienen layout fijo (visto literalmente en el de BEBA: columnas no contiguas, filas de metadata antes del encabezado real) — se agregó un paso de vista previa (`POST .../poblacion/vista-previa`, sin persistir nada) para que el usuario indique la fila de encabezado y el mapeo de columnas antes de la importación real, en vez de asumir un layout fijo.
- `POST .../poblacion` también guarda el Excel original como evidencia (`contexto=POBLACION_MUESTREO`, valor que ya existía en el baseline original desde Sprint 0) — reutiliza `EvidenciaService` del Sprint 4 sin cambios.
- `confirmar` (paso 4.2.3) es **solo validación** — no cambia `fase.estado`. Decisión explícita del usuario: mantiene la puerta abierta para reconfigurar y volver a correr `ejecutar` más adelante (por ejemplo, cuando la IA sugiera partidas específicas distintas) sin quedar atado a la máquina de estados de la fase. El usuario manda la fase a revisión por separado con el endpoint genérico `/fases/{id}/preparar` (Sprint 3).
- Saldos `≤ 0` se excluyen del recorrido sistemático y de la suma de partidas específicas (no se pueden ubicar en un intervalo monetario de ancho cero o negativo) — se quedan visibles en `poblacion_elemento`, solo no participan del cálculo.
- Un elemento con saldo mayor al intervalo puede cubrir varias posiciones de muestreo — se deduplica por elemento (aparece una sola vez en `muestreo_elemento`), comportamiento correcto de MUM, no un bug. Verificado con un test dedicado y con la verificación manual.
- Confirmado con el usuario que todos los endpoints de fase (Sprints 4-6) solo funcionan si el usuario es miembro del proyecto específico de esa fase (`esMiembroDeFase`, resuelve `faseId→proyectoId→proyecto_miembro`), con bypass solo para `SUPERADMIN` — no alcanza con estar logueado ni con ser miembro de otro proyecto.

### Definition of done

- [x] `POST .../poblacion/vista-previa` — primeras ~15 filas crudas, todas las columnas, sin persistir nada
- [x] `POST .../poblacion` — importación real con mapeo de fila-encabezado y columnas, reemplazo completo, guarda evidencia, resetea intervalo/tamaño/resultado previos
- [x] `GET .../poblacion` — paginado + totales
- [x] `POST .../partidas-especificas` — reemplazo completo del set seleccionado (identificación manual, sin IA)
- [x] `GET/PUT .../muestreo` — cuestionario de configuración (upsert, mismo patrón que `materialidad`)
- [x] `POST .../ejecutar` — calcula intervalo/tamaño y corre la selección sistemática, con validación completa antes de dividir (config incompleta, factor no numérico, población vacía → 400)
- [x] `GET .../resultado` — lista `muestreo_elemento`
- [x] `POST .../confirmar` — solo valida que `ejecutar` ya corrió, sin efecto en `fase.estado`
- [x] Tests de integración: 14 nuevos, incluido un `.xlsx` armado en memoria con POI imitando el layout no contiguo real, cálculo determinístico verificado a mano, y el dedupe de elementos con saldo grande (75/75 pasando en total)
- [x] Verificación manual con `curl` contra la app real: flujo completo de punta a punta con un Excel real generado con POI, números confirmados contra el cálculo a mano
- [x] Commit hecho: `muestreo de auditoria` (commit `d0018fc`)

---

## Sprint 5 — completado (referencia histórica)

**Objetivo:** cálculo de materialidad (fase 4.1, dos pasos: global + desempeño), matriz de riesgos y mapa de calor (fase 4.3). Sin integración de IA (resecuenciada a un sprint final dedicado, ver tabla de decisiones).

### Decisiones confirmadas con el usuario durante este sprint

- Dos documentos reales de auditoría (un Excel de cálculo de materialidad y un `.xlsm` de evaluación de riesgos) resolvieron `HANDOFF.md` §14.2 sin necesidad de esperar al Dr. Mendoza: el "redondeo" de materialidad es criterio manual del auditor, no una fórmula; y las bandas de color del mapa de calor no vienen definidas en ningún lado, así que el backend no las calcula — ver tabla de decisiones.
- La tabla `materialidad` del esquema solo modelaba el paso 1 (global). Se agregó la migración aditiva `V3__materialidad_desempeno.sql` (3 columnas nuevas) para cubrir también el paso 2 (desempeño), sin tocar `V1__baseline.sql`.
- Se agregó la migración aditiva `V2__evidencia_contexto_materialidad.sql` (`'materialidad'` al `CHECK` de `evidencia.contexto`) para poder subir el Excel detallado de materialidad como evidencia con contexto propio.
- `rango_pie_min`/`rango_pie_max` están en puntos porcentuales (`3.00` = 3%) en el Excel real, a diferencia de `porcentaje_seleccionado`/`porcentaje_desempeno` que son fracciones (`0.05` = 5%) — el service divide el rango entre 100 antes de calcular `materialidad_criterio_min/max`, verificado contra el ejemplo numérico real del Excel.
- `riesgo` no tiene columna de bloqueo optimista en el esquema base (a diferencia de todo lo de Sprint 4) — se aceptó como limitación conocida en vez de agregar otra migración no pedida, ver deuda técnica.

### Definition of done

- [x] `GET/PUT /fases/{id}/materialidad` — calcula materialidad global y de desempeño; los campos de redondeo son entrada manual del auditor, verificado contra el ejemplo numérico real del Excel (`296266.00 × 0.05 = 14813.30`, `15000.00 × 0.75 = 11250.00`)
- [x] `GET/POST /fases/{id}/riesgos`, `PUT/DELETE /riesgos/{id}` — primer CRUD real del proyecto (no upsert de fila única); `puntuacion` es columna generada de Postgres, mapeada con `@Generated` de Hibernate y verificada con un test dedicado (nunca se escribe desde Java)
- [x] `GET /fases/{id}/riesgos/mapa-calor` — 25 celdas (grilla 5×5 completa, con conteo 0 donde no hay riesgos), sin bandas de color calculadas en el backend
- [x] `sugerido_por_ia` sigue sin usarse — ningún endpoint la escribe todavía, queda para el sprint final de IA
- [x] Migraciones `V2__evidencia_contexto_materialidad.sql` y `V3__materialidad_desempeno.sql` — primeras migraciones después de `V1__baseline.sql`, ambas aditivas
- [x] Tests de integración: 13 nuevos (5 materialidad + 8 riesgo), incluida la verificación de la columna generada y del bloqueo de fase `APROBADO` (61/61 pasando en total)
- [x] Verificación manual con `curl` contra la app real: ejemplo numérico completo de materialidad de punta a punta, CRUD de riesgos + mapa de calor, subida de evidencia con `contexto=MATERIALIDAD`, 409 sobre fase aprobada
- [x] Commit hecho: `materialidad, matriz de riesgos y mapa de calor` (commit `87176c9`)

---

## Sprint 4 — completado (referencia histórica)

**Objetivo:** los 4 formularios de contenido de fases 1 y 2, `StorageService` (GCS) y el módulo de evidencias.

### Decisión confirmada con el usuario durante este sprint

- Todavía no hay proyecto de GCP ni credenciales. `StorageService` se implementó como interfaz con `LocalFileStorageService` (activa, disco local) y `GcsStorageService` (código real completo, inactiva). Se activa con una property cuando exista el proyecto de GCP, sin tocar nada más del código.

### Definition of done

- [x] GET/PUT para los 4 formularios, con listas hijas como reemplazo completo en el PUT
- [x] `FaseService.validarNoAprobada(faseId)` llamado antes de cada PUT de contenido y cada subida/borrado de evidencia — regla 4 de `HANDOFF.md` §6
- [x] `StorageService`: interfaz + `LocalFileStorageService` activa + `GcsStorageService` lista pero inactiva; MIME/tamaño validados antes de subir; ruta `proyecto/{id}/fase/{codigo}/{uuid}-{nombre}`
- [x] `POST /evidencias` (multipart), `GET /proyectos/{id}/evidencias?contexto=...`, `GET /evidencias/{id}/download`, `DELETE /evidencias/{id}`
- [x] `@Version` (bloqueo optimista) en las 4 entidades de contenido, sobre `actualizado_en` sin agregar columna — `OptimisticLockingFailureException` → 409
- [x] Tests de integración sobre el bloqueo de fase aprobada y sobre el reemplazo de listas hijas (14/14 pasando, 48/48 en total)
- [x] Documentación OpenAPI de los 12 endpoints nuevos
- [x] Commit hecho: `contenido fases 1-2 y evidencias` (commit `e3e43c5`)

---

## Sprint 3 — completado (referencia histórica)

**Objetivo:** máquina de estados completa de `fase`, `fase_historial`, notificaciones reales, `auditoria_log` vía AOP, recalculo de `proyecto.estado`.

### Decisiones confirmadas con el usuario durante este sprint (ambas se apartan de la letra de `HANDOFF.md`)

- **`APROBADO` es terminal.** No existe endpoint para desaprobar. Coincide con el propio diagrama de `HANDOFF.md` §6 (sin flecha de salida desde `APROBADO`).
- **Se eliminó el desbloqueo secuencial por completo.** Pedido real de los usuarios operativos para que el flujo no sea burocrático: cualquier sub-fase se puede preparar en cualquier momento, sin importar el estado de las anteriores. Contradice literalmente la regla 5 de `HANDOFF.md` §6 — es una desviación deliberada y confirmada, no un olvido.

### Definition of done

- [x] `POST /fases/{id}/preparar` (operativo), `/aprobar` y `/observar` (revisor, comentario obligatorio en observar)
- [x] Reglas duras: solo transiciones válidas (409 si no), fase `APROBADO` de solo lectura (vía `validarNoAprobada`, listo para que Sprint 4 lo use)
- [x] ~~Desbloqueo secuencial por `orden`~~ — eliminado por decisión del usuario, ver arriba
- [x] Cada transición escribe en `fase_historial` (append-only) y dispara notificaciones a los usuarios relevantes
- [x] `auditoria_log` vía un aspecto AOP (`@Auditable` + `AuditoriaLogAspect`), sin ensuciar los servicios con código de logging repetido
- [x] Recalcular `proyecto.estado` (agregado) cuando cambia el estado de alguna fase, con la fórmula sugerida de `HANDOFF.md` §6
- [x] Tests de integración sobre la máquina de estados y sobre la ausencia de desbloqueo secuencial (13/13 pasando, 34/34 en total)
- [x] `GET /notificaciones` + `PATCH /notificaciones/{id}/leer` (agregado, no estaba en el DoD original — contraparte necesaria de las notificaciones que este sprint empieza a escribir)
- [x] Commit hecho: `motor de flujo, historial y notificaciones` (commit `193beeb`)

---

## Sprint 2 — completado (referencia histórica)

**Objetivo:** CRUD de proyectos, gestión de miembros, seeding transaccional de las 10 fases, RBAC dinámico por proyecto, dashboard.

### Decisiones confirmadas con el usuario durante este sprint

- Editar el proyecto y gestionar miembros (agregar/quitar/cambiar rol) requiere solo ser **miembro** (cualquier rol), no se restringe al grupo Revisor.
- El creador del proyecto se agrega automáticamente como miembro, pero **elige su propio rol** al crear (no queda fijo en GERENTE) — pensado para un estudiante operativo que crea su propio proyecto.
- `HANDOFF.md` §14 punto 7 dejaba el borrado de proyectos como pregunta abierta. Se decidió implementarlo (`DELETE /proyectos/{id}`, borrado físico vía `ON DELETE CASCADE`), pero restringido al grupo Revisor (GERENTE/SUPERVISOR), no a cualquier miembro.
- `GET /proyectos` ya cubre "proyectos de un usuario": autoscoped al JWT de quien llama (todos si es SUPERADMIN). No se agregó un endpoint separado para consultar los proyectos de otro usuario específico.

### Definition of done

- [x] Entidades `Proyecto`, `ProyectoMiembro`, `Fase` (sin máquina de estados — eso es Sprint 3)
- [x] `POST /proyectos` crea el proyecto + siembra las 10 fases en una sola transacción
- [x] CRUD de miembros de proyecto con los 4 roles, incluido cambio de rol de un miembro existente
- [x] Bean `ProyectoSecurity` (`esRevisor`, `esOperativo`, `esMiembro`) para usar con `@PreAuthorize`, cacheado con Caffeine (requirió agregar `spring-boot-starter-cache`)
- [x] `GET /dashboard` agregando proyectos recientes + contadores por estado (sobre el total, no solo recientes) + notificaciones no leídas
- [x] `DELETE /proyectos/{id}` restringido a revisor (decisión del usuario, no estaba en el DoD original)
- [x] Tests de integración sobre el seeding transaccional y sobre `ProyectoSecurity` (10/10 pasando, 21/21 en total)
- [x] Documentación OpenAPI de los 11 endpoints nuevos
- [x] Commit hecho: `proyectos, miembros y RBAC dinamico` (commit `871fc56`)

---

## Sprint 1 — completado (referencia histórica)

**Objetivo:** JWT (login/registro/logout/refresh), tabla `token_revocado`, CRUD de usuarios, guard de SUPERADMIN.

### Definition of done

- [x] `POST /auth/register`, `/auth/login`, `/auth/logout`, `/auth/refresh`, `GET /auth/me`
- [x] `JwtService` + `JwtAuthenticationFilter` + `CustomUserDetails`
- [x] Logout revoca el JWT insertando en `token_revocado`; refresh rota el token (revoca el usado, emite un par nuevo)
- [x] CRUD `/usuarios` (solo SUPERADMIN): listar paginado, crear, editar, borrado lógico (`activo = false`)
- [x] Tests de integración sobre login/logout/refresh y sobre el guard de SUPERADMIN (11/11 pasando)
- [x] Documentación OpenAPI/Swagger de los 9 endpoints (`OpenApiConfig` + `@Tag`/`@Operation`/`@SecurityRequirement`)
- [x] Commit hecho: `feat: sprint 1 - seguridad JWT, CRUD usuarios y documentacion OpenAPI` (commit `1548911`)

---

## Sprint 0 — completado (referencia histórica)

**Objetivo:** dejar la base de datos corriendo localmente con el esquema aplicado por Flyway, y los tests ejecutándose contra una base real con pgvector.

### Entregables (todos hechos)

1. `docker-compose.yml` con PostgreSQL 18 (`pgvector/pgvector:pg18`) para desarrollo local
2. `application.yaml` común (`ddl-auto: validate`) + `application-dev.yaml` con el datasource local
3. Flyway configurado, usando `sad_ucb_postgresql.sql` **verbatim** como `src/main/resources/db/migration/V1__baseline.sql`
4. `TestcontainersConfiguration` ajustado a la imagen `pgvector/pgvector:pg18`
5. `mvn test` pasando con la migración aplicándose de verdad

### Definition of done

- [x] `docker compose up -d` levanta la base sin errores
- [x] `mvn test` pasa y en el log se ve a Flyway aplicando `V1__baseline`
- [x] `docker compose exec db psql -U postgres -d sad_ucb -c "\dt"` lista las 28 tablas
- [x] Commit hecho: `Estructura de proyecto implementada` (commit `c700708`)

---

## Sprints siguientes (resumen)

Ver `HANDOFF.md` sección 12 para el plan completo con duraciones.

| Sprint | Contenido | Estado |
|---|---|---|
| 0 | Infraestructura local, Flyway, Docker Compose | ✅ Completado |
| 1 | Seguridad: JWT, login/registro, CRUD usuarios, guard SUPERADMIN | ✅ Completado |
| 2 | Proyectos, miembros, seeding de las 10 fases, `ProyectoSecurity`, dashboard | ✅ Completado |
| 3 | Motor de flujo: máquina de estados, historial, notificaciones, auditoría | ✅ Completado |
| 4 | Contenido fases 1 y 2 + `StorageService` (GCS) + evidencias | ✅ Completado |
| 5 | Materialidad, matriz de riesgos, mapa de calor (**sin** integración IA — ver nota abajo) | ✅ Completado |
| 6 | Muestreo completo (Excel, cálculo, resultado — candidatos por IA quedan afuera, ver nota) | ✅ Completado |
| 7A | Hallazgos, diccionario, evaluación, MPA (estado + subida final/programas, sin `.docx`) | ✅ Completado |
| 7B | Generación del borrador del MPA en `.docx` | ✅ Completado |
| 8 | Hardening: tests, despliegue a Cloud Run, documentación | Próximo |
| 9 (nuevo) | Sprint dedicado a IA: microservicio Python + Gemini API, ambos puntos del candado pedagógico (sugerencia de riesgos y candidatos de muestreo) conectados de una sola vez | Pendiente (después del 8, ver decisión de resecuenciamiento abajo; bloqueado además por el método de pago de Gemini) |

> **Decisión de resecuenciamiento (2026-08-25):** los dos puntos de integración con IA (`HANDOFF.md` §7) se sacan de los Sprints 5 y 6 y se agrupan en un sprint final dedicado, después del Sprint 8. Motivo: el usuario quiere llegar más rápido a un backend+frontend funcional sin IA para que el director (Dr. Javier Mendoza) pueda revisar el avance antes de invertir tiempo en la parte de IA. Además, el plan es usar **Gemini por API** (ya que el despliegue es en Google Cloud) en vez de un LLM propio, pero **el método de pago/facturación de esa API todavía no está definido** — otro motivo para no bloquear los sprints intermedios con esto. Ver fila correspondiente en "Decisiones tomadas" y en "Deuda técnica" más abajo.

> **Decisión de diseño para el sprint de IA — enmascarado de datos sensibles (2026-08-26, adelantada, no se implementa todavía):** algunos de los datasets de ejemplo que usa la cátedra pueden traer datos sensibles reales (nombres de clientes, códigos, montos). Antes de armar cualquier prompt hacia el microservicio Python/Gemini, **este backend** (no el microservicio Python) debe tokenizar los campos sensibles del dominio (ej. `poblacion_elemento.cliente`, `poblacion_elemento.codigo`, nombre de la empresa en `proyecto`) reemplazándolos por tokens estables (`CLIENTE_001`, `CLIENTE_002`...), con el mapeo token→valor real guardado solo en memoria durante esa request (nunca persistido). El texto tokenizado es lo único que sale hacia Python/Gemini. Cuando vuelve la respuesta de la IA, este backend la recorre y reemplaza los tokens por los valores reales antes de guardarla o mostrarla al usuario. Se decide hacerlo acá y no en el microservicio Python porque este backend es el dueño del modelo de dominio (sabe qué columnas son sensibles porque son tipadas, no texto libre) — ponerlo en Python duplicaría ese conocimiento de dominio entre dos codebases. Implementar cuando arranque el Sprint 9 (IA), en el punto donde se arma el payload para `IaClient`/`RestClient` (contrato de `HANDOFF.md` §7).

---

## Decisiones tomadas durante el desarrollo

Registra aquí cualquier decisión técnica que se aparte de lo definido en `HANDOFF.md`, con su justificación. Esto sirve además como insumo para el capítulo de implementación de la tesis.

| Fecha | Decisión | Motivo |
|---|---|---|
| 2026-08-19 | Spring Boot 4.1.0 en vez de 3.5.x | La línea 3.5 dejó de recibir releases OSS en junio 2026 |
| 2026-08-19 | Cliente `google-cloud-storage` directo en vez del starter de Spring Cloud GCP | El starter aún no soporta Boot 4.1 (solo hasta 4.0.x) |
| 2026-08-19 | Apache POI (XWPF) para generar el .docx del MPA, en vez de docx4j | POI ya se necesita para leer Excel; una dependencia menos |
| 2026-08-19 | Sin dependencia de pgvector en Java | El backend no toca la tabla de embeddings; eso es del servicio Python |
| 2026-08-19 | Volumen de `docker-compose.yml` montado en `/var/lib/postgresql` (no `/var/lib/postgresql/data`) | Postgres 18+ cambió la convención de layout de datos (`pg_ctlcluster`-style); montar en `/data` como antes hace que el contenedor falle al arrancar |
| 2026-08-19 | `TestcontainersConfiguration` usa `pgvector/pgvector:pg18` con `.asCompatibleSubstituteFor("postgres")` | Requerido por `PostgreSQLContainer` para aceptar una imagen que no es la oficial `postgres`; necesario porque el baseline usa `CREATE EXTENSION vector` |
| 2026-08-19 | Primer SUPERADMIN sembrado por un `CommandLineRunner` (`AdminBootstrapRunner`, `@Profile("dev")`) en vez de un INSERT en Flyway o un paso manual | Evita el problema de huevo-y-gallina de `/usuarios` (solo-SUPERADMIN) sin agregar datos de seed a la migración de esquema; decisión confirmada con el usuario |
| 2026-08-19 | `/error` agregado a `permitAll()` en `SecurityConfig` | Sin esto, el reenvío interno de Spring Boot a `/error` tras un 403 se re-evaluaba como request anónimo contra `.anyRequest().authenticated()`, y el `authenticationEntryPoint` sobrescribía el 403 original con un 401 vacío. Bug real encontrado en la verificación manual, no cubierto por los tests MockMvc porque MockMvc no reproduce el forward real a `/error` |
| 2026-08-19 | `AccessDeniedHandler` propio (cuerpo JSON tipo `ProblemDetail`, `UTF-8` explícito) en vez del handler por defecto de Spring Security | El default de Spring Security devuelve un 403 con body vacío; el handler propio mantiene el mismo formato de error que `GlobalExceptionHandler`. El charset UTF-8 es explícito porque `HttpServletResponse.getWriter()` usa ISO-8859-1 por defecto y mutilaba las tildes |
| 2026-08-19 | `UserDetailsServiceAutoConfiguration` excluida en `BackendApplication` | Sin la exclusión, Spring Boot genera un usuario/password en memoria no usado (login manual vía `AuthService`, no vía `AuthenticationManager`) y lo imprime en cada arranque — ruido y una credencial de más dando vueltas |
| 2026-08-20 | Editar proyecto y gestionar miembros requiere solo `esMiembro` (cualquier rol), no `esRevisor` | Decisión explícita del usuario — más permisivo que la propuesta inicial |
| 2026-08-20 | El creador de un proyecto elige su propio rol (`rolCreador` en el request) en vez de quedar fijo en GERENTE | Decisión del usuario, para el caso de un estudiante operativo (SENIOR/JUNIOR) que crea su propio proyecto y no va a revisar nada |
| 2026-08-20 | Se implementó `DELETE /proyectos/{id}` (borrado físico) restringido a `esRevisor` | `HANDOFF.md` §14.7 lo dejaba abierto ("probablemente no deberían borrarse"); el usuario decidió que exista igual, con esa salvaguarda |
| 2026-08-20 | `ProyectoMembresiaCache` separado de `ProyectoSecurity` en dos beans | `@Cacheable` no funciona si el método cacheado se llama desde el mismo bean (auto-invocación no pasa por el proxy de Spring); separarlos en beans distintos y llamarse "desde afuera" sí cachea de verdad |
| 2026-08-20 | Se agregó `spring-boot-starter-cache` al `pom.xml` | La dependencia `caffeine` sola no trae `CaffeineCacheManager` (vive en `spring-context-support`, que no estaba en el classpath); sin el starter, `CacheConfig` no compilaba |
| 2026-08-20 | Progreso % en `GET /proyectos/{id}/fases` calculado como `% de sub-fases APROBADO por fase padre` | Fórmula no confirmada — `HANDOFF.md` §14.3 la deja como pregunta abierta con los tutores. Da 0% en este sprint porque la máquina de estados (Sprint 3) todavía no existe; fácil de ajustar cuando se confirme la regla real |
| 2026-08-20 | `APROBADO` es un estado terminal de fase — no hay endpoint para desaprobar | Decisión del usuario; coincide con el propio diagrama de `HANDOFF.md` §6 (sin flecha de salida desde `APROBADO`) |
| 2026-08-20 | Se eliminó el desbloqueo secuencial de fases por completo | Pedido real de los usuarios operativos (no burocrático); contradice literalmente la regla 5 de `HANDOFF.md` §6. `orden` queda solo para uso visual del frontend |
| 2026-08-20 | `spring-boot-starter-aspectj` en vez de `spring-boot-starter-aop` | Ese artifact ya no existe en el BOM de Boot 4.1 — se renombró (mismo patrón que otros starters restructurados en esta versión) |
| 2026-08-20 | `auditoria_log.detalle` (jsonb) mapeado con `@JdbcTypeCode(SqlTypes.JSON)` sobre un campo `String`, contenido armado a mano sin Jackson | Evita la ambigüedad Jackson 2 vs 3 de Boot 4.1; funcionó sin ajustes en la verificación manual |
| 2026-08-20 | Se agregaron `GET /notificaciones` y `PATCH /notificaciones/{id}/leer`, fuera del DoD original del Sprint 3 | Sin esto las notificaciones que el sprint empieza a escribir serían de solo escritura — nadie podría leerlas |
| 2026-08-25 | `StorageService` con `LocalFileStorageService` activa (disco local) y `GcsStorageService` inactiva | Decisión del usuario: todavía no hay proyecto de GCP ni credenciales. Se cambia con `sad-ucb.storage.tipo` cuando existan, sin tocar el resto del código |
| 2026-08-25 | `@Version` de Hibernate sobre la columna `actualizado_en` existente, en vez de agregar una columna `version` numérica | El SQL baseline (fuente de verdad) no tiene columna de versión en las 4 tablas de contenido; Hibernate soporta timestamps como columna `@Version` directamente. Verificado con un test que fuerza el conflicto real |
| 2026-08-25 | `ContextoEvidenciaConverter` (`AttributeConverter`) para `evidencia.contexto` | El `CHECK` de esa columna usa valores en minúscula (`cuestionario_ci`...), inconsistente con el resto del esquema (mayúscula). Se resolvió con un converter en vez de romper la convención de nombres de enum del resto del código |
| 2026-08-25 | `MaxUploadSizeExceededException` mapeada a 400 en `GlobalExceptionHandler` | El límite de tamaño de Spring (`spring.servlet.multipart.max-file-size`) se dispara antes que la validación manual del service cuando ambos coinciden; sin el handler, un archivo muy grande devolvía un error crudo no formateado |
| 2026-08-25 | Los dos puntos de integración con IA (sugerencia de riesgos en 4.3, candidatos de muestreo en 4.2) se sacan de los Sprints 5 y 6 y se agrupan en un sprint final dedicado (después del Sprint 8, "hardening") | Decisión del usuario: prioriza tener backend+frontend funcional sin IA cuanto antes para que el Dr. Javier Mendoza (director) revise el avance. Además se planea usar Gemini por API (Google Cloud) en vez de un LLM propio, pero el pago/facturación de esa API todavía no está resuelto — no conviene que eso bloquee sprints intermedios |
| 2026-08-25 | Excel de materialidad analizado (`Hoja de cálculo sin título.xlsx`, provisto por el usuario) — el "redondeo" NO es una fórmula, es un valor tipeado a mano por el auditor (criterio profesional). Cierra `HANDOFF.md` §14.2 sin necesidad de esperar al Dr. Mendoza | Fórmulas reales encontradas: **(1) Materialidad global** = `montoBase × porcentajeSeleccionado` (ej. `296.266 × 5% = 14.813,3`), seguido de un campo de redondeo manual (ej. `→ 15.000`). **(2) Materialidad de desempeño** = `materialidadGlobalRedondeada × porcentajeDesempeno` (rango sugerido 70-80%, ej. `15.000 × 75% = 11.250`), con su propio redondeo manual (ej. `→ 11.300`). El Excel además calcula una "materialidad específica por cuenta" (ej. Activo Fijo) con `errorTolerable = materialidadDesempenoRedondeada × √(saldoCuenta / saldoTotal)`, pero el usuario decidió que ese tercer paso NO se implemente en el sistema — queda solo en el Excel que se sube como evidencia |
| 2026-08-25 | Sprint 5 calcula materialidad global + materialidad de desempeño (pasos 1 y 2), no la materialidad específica por cuenta (paso 3) | Decisión del usuario tras revisar el Excel real: el paso 3 es detalle que vive en el Excel subido, no necesita replicarse en el sistema |
| 2026-08-25 | Nueva migración Flyway `V2__evidencia_contexto_materialidad.sql` que agrega `'materialidad'` al `CHECK` de `evidencia.contexto`, en vez de reusar `'otro'` para el Excel detallado de materialidad | Decisión explícita del usuario. Es la primera desviación de la regla "`sad_ucb_postgresql.sql` se usa verbatim" — pero es aditiva (no modifica `V1__baseline.sql`, que sigue intacto) y coincide con lo que el propio `HANDOFF.md` §8 anticipa para un tipo de documento nuevo ("agregar un valor al CHECK, no crear una tabla") |
| 2026-08-26 | Nueva migración Flyway `V3__materialidad_desempeno.sql` (3 columnas: `porcentaje_desempeno`, `valor_desempeno_calculado`, `valor_desempeno_redondeado`) | La tabla `materialidad` del baseline solo modelaba el paso 1 (materialidad global); el usuario había elegido cubrir también el paso 2 (materialidad de desempeño). Migración aditiva, mismo precedente que la V2, no toca `V1__baseline.sql` |
| 2026-08-26 | `materialidad_criterio_min/max` se calculan como `valorBase × (rangoPieMin/Max ÷ 100)`, no `valorBase × rangoPieMin/Max` directo | En el Excel real, `rango_pie_min/max` están en puntos porcentuales (`3.00` = 3%), a diferencia de `porcentaje_seleccionado`/`porcentaje_desempeno` que son fracciones (`0.05` = 5%) — mismo nombre de patrón ("porcentaje") pero dos escalas distintas en la fuente real. Verificado contra el ejemplo numérico del Excel (`296266.00 × 0.03 = 8887.98`) |
| 2026-08-26 | `riesgo.puntuacion` (columna `GENERATED ALWAYS AS (impacto * probabilidad) STORED`) se mapea con `@Generated(event = {INSERT, UPDATE})` de Hibernate + `insertable=false, updatable=false` | Primera columna calculada por Postgres que se mapea en el proyecto. Hibernate 7.4.1 la repuebla sola tras el flush, sin necesidad de `entityManager.refresh()` — verificado con un test dedicado que crea un riesgo sin mandar `puntuacion` y confirma que la respuesta la trae calculada |
| 2026-08-26 | `riesgo` no tiene bloqueo optimista (`@Version`) — a diferencia de todas las entidades de contenido de Sprint 4 | El esquema base no tiene columna `actualizado_en`/versión en `riesgo`. Se aceptó como limitación conocida en vez de agregar otra migración no solicitada: cada riesgo es una fila chica normalmente editada por un solo auditor a la vez, no un formulario compartido. Documentado en deuda técnica, no silenciado |
| 2026-08-26 | El mapa de calor (`GET /fases/{id}/riesgos/mapa-calor`) no calcula bandas "bajo/moderado/alto" — el backend solo entrega `{impacto, probabilidad, puntuacion, cantidadRiesgos}` para las 25 celdas | Ni el Excel de materialidad ni el `.xlsm` de riesgos analizados con el usuario definen un umbral numérico para las bandas; es una decisión de presentación visual, no una regla de auditoría. Se deja como decisión del frontend, ver `NEXT_STEPS.md` sesión del 2026-08-26 |
| 2026-08-28 | Fórmula del intervalo/tamaño de muestreo confirmada analizando tres Excel reales de la cátedra (SOBOCE, BEBA, y un ejemplo genérico de ranking) | `intervalo = materialidad_ejecucion / factor_confianza`, `tamaño = CEILING((valor_monetario_poblacion − Σ partidas específicas) / intervalo)` — confirmado por dos casos prácticos independientes, coincide con lo que `HANDOFF.md` §14.1 ya sospechaba. Cierra el punto sin necesidad de esperar al Dr. Mendoza |
| 2026-08-28 | Selección de elementos aleatorios: muestreo sistemático por intervalo monetario, no ranking con `RAND()` | Decisión del usuario. El ranking con `RAND()` que mostraba el tercer Excel es una técnica de muestreo aleatorio simple (no pesada por saldo), de otra parte del curso — no específica a Muestreo de Unidades Monetarias (MUM), que es la técnica que ya implica toda la fórmula de intervalo/tamaño |
| 2026-09-24 | La matriz riesgo inherente x riesgo de control se queda como está, **no se alinea con la del papel de la cátedra** | Decisión del usuario: *"dejémoslo en lo establecido por las NIA, solo lo cambiamos si lo solicita explícitamente"*. Coinciden en 3 de 9 casos; la del papel es `el menor de los dos` y la nuestra queda más alta en las otras seis. Que inherente Alto x control Bajo dé riesgo **Bajo** es discutible frente a la NIA 200. Del lado conservador el error es pedir más evidencia de la necesaria; del otro, firmar con menos respaldo. **Tiene consecuencia medida**: alimenta el factor de 4.2, y con los datos de MACOFI su papel saca 136 elementos y este modelo 242. El razonamiento está en el javadoc de `ModeloRiesgoAuditoria.incorreccionMaterial`, que es donde se va a buscar |
| 2026-08-28 | `POST .../muestreo/poblacion/vista-previa` nuevo (no estaba en `HANDOFF.md` §10) — parsea las primeras ~15 filas crudas sin persistir nada, para que el usuario elija fila de encabezado y mapeo de columnas antes de importar de verdad | Los Excel de población reales no tienen layout fijo — visto literalmente en el Excel de BEBA (número de fila en columna B, código en C, cliente partido entre E y F, saldo en K, con columnas irrelevantes en el medio). Un parser rígido con columnas fijas se rompería con archivos reales |
| 2026-08-28 | `POST .../muestreo/poblacion` guarda el Excel original como evidencia (`contexto=POBLACION_MUESTREO`) además de parsear las filas, reutilizando `EvidenciaService` del Sprint 4 sin cambios | El valor `'poblacion_muestreo'` ya existía en el `CHECK` de `evidencia.contexto` desde el baseline original (Sprint 0) — no hizo falta ninguna migración nueva para esto, a diferencia de `'materialidad'` en el Sprint 5 |
| 2026-08-28 | `confirmar` (`POST .../muestreo/confirmar`) es solo validación — no cambia `fase.estado` | Decisión explícita del usuario: mantiene la puerta abierta para reconfigurar y volver a ejecutar el muestreo más adelante (por ejemplo, cuando la IA sugiera partidas específicas distintas) sin quedar atado a la máquina de estados de la fase. El usuario manda la fase a revisión por separado con `/fases/{id}/preparar` (Sprint 3) |
| 2026-08-28 | Saldos `≤ 0` en `poblacion_elemento` se excluyen del cálculo de muestreo (recorrido sistemático y suma de partidas específicas), pero se quedan visibles en la vista previa de población | No se pueden ubicar en un intervalo monetario de ancho cero o negativo — decisión técnica propia, no viene de ningún documento de referencia, tomada por consistencia matemática del algoritmo |
| 2026-08-28 | `MuestreoConfiguracionInvalidaException` (400) nueva, separada de `ArchivoInvalidoException` | `ArchivoInvalidoException` ya existía para problemas del archivo Excel en sí (MIME, tamaño, celdas no numéricas); los errores de "falta configurar antes de ejecutar" o "factor de confianza no numérico" no son sobre un archivo, así que se les dio su propia excepción en vez de sobrecargar el significado de la existente |
| 2026-08-28 | Escala de nota de `evaluacion`: 0-100 | Decisión del usuario, resuelve `HANDOFF.md` §14.6. Falta agregar el `CHECK (nota BETWEEN 0 AND 100)` cuando se implemente el módulo en el Sprint 7 |
| 2026-08-28 | `diccionario_documento.categoria` se reduce de 3 valores (`PLANTILLA`/`NORMATIVA`/`VIDEO`) a 2 (`DOCUMENTO`/`VIDEO`), y se agrega una columna `descripcion` (texto libre) | Decisión del usuario: `categoria` deja de ser una clasificación de contenido y pasa a ser el tipo de render en el frontend (archivo descargable vs. reproductor de video) — evita tener que agregar una categoría nueva cada vez que aparezca un tipo de documento distinto (plantilla, norma, guía...); `descripcion` es donde va esa nomenclatura específica. Como el módulo diccionario todavía no existe en el backend, no hay datos que migrar — se implementa así desde el arranque del Sprint 7, sin pasar primero por los 3 valores originales |
| 2026-08-31 | Sprint 7 dividido en 7A (todo lo que no depende de la plantilla del MPA) y 7B (generación del `.docx`, pendiente de esa plantilla) | Decisión del usuario, mismo espíritu que el resecuenciamiento de la IA (2026-08-25) — no perder tiempo de desarrollo esperando un solo documento que todavía no llegó |
| 2026-08-31 | `diccionario` categoría `VIDEO` es siempre un enlace externo (YouTube/Drive/Vimeo) — nunca se sube el archivo de video, ni siquiera con un límite de tamaño más grande | Decisión del usuario: los videos educativos superan fácil los 25MB del límite global de subida; un enlace evita el problema de raíz sin necesitar infraestructura de streaming ni un límite especial. `categoria=DOCUMENTO` sí sube el archivo real vía `StorageService` |
| 2026-08-31 | `diccionario` no reutiliza la tabla `evidencia` para los archivos subidos — llama `StorageService` directo | `evidencia.proyecto_id` es `NOT NULL` en el esquema; los documentos del diccionario no pertenecen a ningún proyecto específico, así que no pueden vivir en `evidencia`. Confirmado en el código que `StorageService` ya era genérico (no sabe nada de proyecto/fase), solo `EvidenciaService` construye la ruta con esa convención |
| 2026-08-31 | `evaluacion`: puede calificar un revisor del proyecto (`esRevisor`), no un rol de "docente" separado | Decisión del usuario — el esquema no tiene un rol de docente (solo SUPERADMIN/USUARIO a nivel sistema, GERENTE/SUPERVISOR/SENIOR/JUNIOR a nivel proyecto); calificar queda como una atribución más del revisor dentro de su propio proyecto |
| 2026-08-31 | `hallazgo`: cualquier miembro del proyecto puede crear/editar/borrar (`esMiembro`) | Decisión del usuario, mismo criterio que el resto del contenido desde el Sprint 2 (no se restringe a revisor) |
| 2026-08-31 | `mpa.bloqueado` se marca automático al subir el MPA final (`POST /fases/{id}/mpa/final`), sin endpoint separado para bloquear | Decisión del usuario — subir la versión final se considera el cierre del MPA en el mismo paso |
| 2026-08-31 | Conflicto real encontrado en el esquema: `evaluacion.nota` era `NUMERIC(4,2)` (máximo 99.99), pero la escala acordada es 0-100 — se amplió a `NUMERIC(5,2)` vía la migración `V5` para poder representar el 100 exacto | Sin la ampliación, un estudiante con nota perfecta rompía el `CHECK (nota BETWEEN 0 AND 100)` que se estaba por escribir. Confirmado con el usuario antes de escribir la migración (mismo precedente que las migraciones aditivas de sprints anteriores) — verificado con un test que confirma que 100.00 exacto es aceptado |
| 2026-08-31 | Fase padre 5 dividida de 1 sub-fase (`"5"`, Elaboración del MPA) a 2 (`"5.1"` Programas de auditoría, `"5.2"` Elaboración del MPA) — 11 sub-fases en total | Pedido de la cátedra, confirmado por el usuario. Como "Programas de auditoría" es solo subida de archivos (mismo criterio que cuestionarios/flujogramas, 3.1/3.2), no necesitó módulo nuevo — se sube directo con `POST /evidencias` (`contexto=PROGRAMA_AUDITORIA`), sin envoltorio. Se sacó `POST /fases/{id}/programas-auditoria` de `mpa` por quedar redundante. Cambio solo en `FaseCatalogo.java` (catálogo Java, no la tabla `fase` del esquema) — sin migración |
| 2026-09-01 | No hace falta API Gateway | El frontend solo habla con este backend (único punto de entrada público, con su propio JWT/RBAC); el microservicio Python de IA (`HANDOFF.md` §7) es interno, invocado server-to-server por este backend, nunca expuesto directo al frontend. Cuando se despliegue, el control de acceso a Python se resuelve con ingress "internal" de Cloud Run o auth IAM service-to-service, no con un gateway — agregar uno sería sobre-ingeniería para dos servicios (uno público, uno interno) con un solo consumidor (el propio frontend) |
| 2026-09-01 | Sprint 8 (Hardening) se hace en dos tandas: primero lo que no depende de GCP (`Dockerfile`, CI), después el despliegue real a Cloud Run/GCS cuando exista la cuenta | Decisión del usuario tras análisis de opciones: no bloquear el avance por una cotización/pago todavía sin resolver, mismo espíritu que el resecuenciamiento de la IA. Mientras tanto se desarrolla el frontend contra lo que ya existe — es seguro hacerlo porque `StorageService` abstrae local/GCS detrás del mismo contrato REST, y el contrato de IA (`HANDOFF.md` §7) solo agrega endpoints nuevos, no cambia los existentes |
| 2026-09-01 | CORS configurado vía `sad-ucb.cors.allowed-origins` (property con default de dev, sobreescribible por `SAD_UCB_CORS_ALLOWED_ORIGINS`) | Gap real encontrado al revisar si el backend ya estaba listo para conectarse con el frontend — no existía ninguna configuración de CORS, lo que habría bloqueado toda llamada del navegador desde un origen distinto. Mismo patrón que `JWT_SECRET` para no hardcodear el valor real de producción |
| 2026-09-01 / 2026-09-03 | Agregar miembros a un proyecto pasa a ser por **invitación con consentimiento** (email → aceptar/rechazar), no agregado directo por `usuarioId` | Gap real encontrado al rehacer el mockup de "Nuevo proyecto": `GET /usuarios` (única forma de resolver un id) es SUPERADMIN-only, así que un miembro normal no podía buscar a un colega. Recomendado el 2026-09-01, implementado el 2026-09-03 (ver nota de sesión) — `POST /proyectos/{id}/miembros` por `usuarioId` sigue existiendo (no se sacó), pero la invitación por email es el camino recomendado desde el frontend |
| 2026-09-03 | "Progreso %" mide sub-fases con contenido cargado (`estado != null`), no sub-fases aprobadas | El propio mockup mostraba 100% junto a "En revisión" — imposible si el % midiera aprobación. Sin confirmación formal de los tutores, pero la evidencia ya apuntaba a esta lectura; decisión del usuario para cerrar el placeholder |
| 2026-09-03 | Sin límite máximo de miembros por proyecto; sin mínimo exigido en la creación; pero no se puede dejar un proyecto sin ningún revisor o sin ningún operativo una vez que ya llegó a tener ambos | Sin ambos roles, `preparar`/`aprobar` quedan bloqueados para cualquiera que no sea SUPERADMIN. No se exige el balance en la creación a propósito, para no chocar con el flujo de "crear solo, invitar al equipo después" recién construido |
| 2026-09-11 | La base de conocimiento de la IA (RAG) se gestiona desde el diccionario: el SUPERADMIN marca qué documentos indexa la IA (`POST/DELETE /diccionario/{id}/ia`), en vez de la "carga inicial" única de `POST /ia/indexar-nia` | Decisión del usuario, que además aprobó la migración `V17`. Una sola fuente (la IA cita lo mismo que el estudiante puede abrir), actualizable sin programador después de la tesis, y ya comprometida en el documento de tesis (caso de uso del Superadministrador y RNF-06). Solo la base normativa necesita gestión: los datos del proyecto los arma el backend en cada consulta |
| 2026-09-11 | La indexación es síncrona: el backend espera al servicio de IA dentro de la misma petición (tope `sad-ucb.ia.timeout-respuesta`, 5 min; el frontend espera 6) | En Cloud Run, con CPU asignada solo durante las peticiones, el trabajo en segundo plano después de responder se queda sin CPU. Así no hacen falta colas ni Cloud Tasks; el estado (`INDEXANDO`/`INDEXADO`/`ERROR`) se confirma por pasos, sin sostener una transacción mientras se espera |
| 2026-09-11 | `nia_fragmento.documento_id` con `ON DELETE CASCADE` | Única excepción a "un solo escritor" en `nia_fragmento`: el cascade borra los fragmentos cuando Spring elimina el documento del diccionario, aunque la IA esté caída. El código Java nunca toca esa tabla |
| 2026-09-11 | `IaClient` con dos implementaciones (`HttpIaClient`, `IaNoConfiguradaClient`) elegidas por `sad-ucb.ia.url`, sin `@ConditionalOnProperty` | Mismo patrón que `StorageService`. La propiedad siempre existe (vacía por defecto), así que la condición la daría por activa; se elige en `IaClientConfig`. Sin URL, la IA responde 503 (degradación elegante). El mismo cliente servirá para los dos puntos del candado |
| 2026-09-11 | El multipart hacia la IA se arma con `LinkedMultiValueMap` + `HttpEntity`, no con `MultipartBodyBuilder` | `MultipartBodyBuilder` carga tipos de reactive-streams, que este backend no tiene: `NoClassDefFoundError` encontrado en los tests |
| 2026-09-16 | El `detail` de los errores **no expone cómo está armado el sistema**: nada de mensajes crudos de Spring (en inglés y nombrando tipos de Java), rutas internas del storage ni valores recibidos devueltos tal cual. Lo que sirve para diagnosticar va al log | Pedido del usuario por seguridad, a partir del mismo cambio en el frontend (su mensaje de red decía "¿El backend está corriendo en :8080?"). Los nombres de parámetros **sí** se mencionan: son parte del contrato público de la API y sin ellos no se sabe qué corregir. El login ya cumplía: responde "Email o contraseña incorrectos" en los dos casos |
| 2026-09-16 | `ProyectoMembresiaCache` se invalida a mano en cada cambio de membresía, dos veces: al momento y al confirmar la transacción. El TTL de 60 s queda solo como red de seguridad | Hasta ahora nunca se invalidaba: quitar a alguien le dejaba un minuto de acceso, un rol cambiado seguía rigiendo el anterior y quien consultó un proyecto antes de aceptar la invitación recibía 403 durante un minuto. No es `@CacheEvict` porque descarta una sola vez y antes del commit; en ese intervalo una petición concurrente todavía lee la fila vieja y la vuelve a cachear |
| 2026-09-16 | **El MPA se bloquea al preparar la sub-fase 5.2, no al subir la versión final**. `GET /mpa` deriva `bloqueado` del estado de la fase (`PREPARADO`/`APROBADO`, `fechaBloqueo` = `preparadoEn`); con la fase `PREPARADO`, subir o borrar una evidencia `MPA_FINAL` responde 409 "MPA bloqueado"; observar desbloquea. Reemplaza la decisión anterior («subir marca bloqueado automáticamente», confirmada con el usuario en el Sprint 7) | Decisión del usuario: por error humano se puede subir el documento equivocado, y quedaba como el final. Derivarlo en vez de guardarlo evita que se desincronice y hace que la observación desbloquee sola. El control va en `EvidenciaService` para que rija también por `/evidencias`. Antes `bloqueado` no impedía nada: solo era una marca |
| 2026-09-16 | **Bloqueo optimista con `version` también en materialidad (4.1), configuración de muestreo (4.2) y edición de riesgo (4.3)**, con el mismo contrato que 1.1–2.2: `version` opcional en el request, 409 "Conflicto de edición" sin escribir si no coincide, `null` no compara | Esas tres entidades tenían `@Version` pero el DTO no la llevaba, así que solo se detectaban escrituras simultáneas en vuelo y en el resto ganaba el último sin aviso. Se descartó el bloqueo pesimista (se traba si alguien abandona la edición) y la coedición en tiempo real (desproporcionado). En muestreo la fila también cambia al subir población o ejecutar: eso hecho por otro cuenta como conflicto, a propósito |
| 2026-09-17 | **Modelo de riesgo de auditoría en la 4.3**: se guarda `riesgo_control` y `riesgo_deteccion`; el **riesgo inherente** es la banda de `puntuacion` y el de **incorrección material** es inherente × control, los dos derivados en `ModeloRiesgoAuditoria`. El de detección se sugiere como inverso y lo decide el auditor | Decisión del usuario: la matriz era de gestión de riesgos y no contemplaba las NIA. El inherente no se pregunta porque el mapa de calor ya lo mide (NIA 315: verosimilitud y magnitud); con dos escalas en paralelo un riesgo podía salir verde en el mapa y con incorrección material alta al lado. Derivar en vez de guardar evita que un dato calculado quede desincronizado, igual que `puntuacion` |
| 2026-09-17 | **Los cortes de las bandas (5 y 12) pasan a ser regla de dominio del backend**, no solo color del frontend | La banda dejó de ser presentación: es el riesgo inherente y entra en la sección 6 del documento del MPA, que se genera en el servidor. Revierte a medias la decisión del 2026-08-26. Están duplicados con `src/lib/riesgo.ts` del frontend, con comentarios cruzados y los mismos nueve pares testeados de los dos lados |
| 2026-09-19 | **`marco_regulatorio_especifico` se parte en `marco_regulatorio` + `marco_normativo`** (V20, renombrando la columna vieja), y se suma `objetivos_estrategias` | Pedido de la cátedra: un solo campo mezclaba el entorno legal del NEGOCIO (ASFI, Ley 393, SIN) con el marco técnico del TRABAJO (NIIF para preparar, NIA para auditar). La confusión estaba en el propio repo (`MpaControllerTest` sembraba "NIA" en el campo regulatorio) y en la base local. Se renombró en vez de crear+migrar+borrar: conserva el dato y el único cliente es el frontend de este trabajo. El texto viejo no se parte solo — no hay forma de hacerlo bien sin leerlo. `objetivos_estrategias` es el único campo que no se puede reemplazar con un archivo adjunto: va al MPA y alimenta la matriz de riesgos de la 4.3 |
| 2026-09-19 | **El numeral 10 del MPA («Normas y disposiciones legales aplicables») se llena con los dos marcos**, y el numeral 1 remite a él en vez de repetir el texto | Ese numeral nacía siempre con `[Completar]` y es exactamente lo que estos campos contienen. No se duplica el párrafo en las dos secciones porque el `.docx` se edita a mano en Word antes de entregarse: dos copias divergen a la primera corrección. La remisión solo aparece si hay algún marco cargado; con los dos vacíos, el numeral 1 marca el hueco como siempre |
| 2026-09-20 | **El rol de sistema `SUPERADMIN` pasa a llamarse `ADMINISTRADOR`** (migración `V21`) | "Superadmin" prometía más de lo que el rol debe ser. Acompaña al recorte de poder de la misma fecha: administra el sistema, no manda sobre el trabajo de auditoría. No se conserva el valor viejo como alias — el único cliente es el frontend de este trabajo y se actualiza junto con la migración |
| 2026-09-20 | **Separación de funciones: el pase libre del administrador sobre proyectos ajenos queda en solo lectura** (`ProyectoSecurity.bypassDeLectura`, concedido solo en GET/HEAD), con una única excepción explícita en `DELETE /proyectos/{id}` | Podía preparar y aprobar las 11 sub-fases de cualquier proyecto sin ser miembro, o sea saltarse la regla que el sistema les exige a sus usuarios (quien prepara no aprueba): es el primer hallazgo que un auditor de TI escribiría sobre este software. La regla vive en un solo método y no repartida por decenas de `@PreAuthorize` porque varios controladores anotan la clase entera, cubriendo lecturas y escrituras juntas; así cubre también los endpoints futuros. Se apoya en el verbo HTTP porque es lo que distingue mirar de modificar en esta API |
| 2026-09-20 | **La administración de usuarios se registra en `auditoria_log` desde `AuditoriaService`, no con `@Auditable`** | Dos motivos de fondo: el aspecto arma el detalle con `toString()` de cada parámetro, así que anotar `crear(UsuarioCreateRequest)` habría escrito **la contraseña en texto plano** en la bitácora; y el rol *anterior* solo se puede contar leyéndolo antes de escribir, cosa que un `@AfterReturning` no puede. De paso se endureció el aspecto: serializa solo escalares y reemplaza cualquier objeto por el nombre de su tipo |
| 2026-09-20 | **Un administrador puede delegar el rol y suspender a otro; lo que se agrega no es jerarquía sino registro y aviso** | ISO/IEC 27001 A.8.2 y NIST SP 800-53 AC-2/AC-6 no piden jerarquías entre administradores, piden controles alrededor del privilegio, y la industria (Google Workspace, Entra, AWS IAM, GitHub) permite la suspensión entre pares. Los controles que ya existían (acción reversible, nadie se deja a sí mismo afuera, siempre queda uno activo) se completan con la bitácora y con una notificación a los demás administradores. Un administrador único sería además un punto de falla: el rescate exige reiniciar el servidor |
| 2026-09-20 | **El filtro de la bitácora se arma con `Specification` (criteria) y no con `@Query` + `:param IS NULL`**, que es el patrón del resto del proyecto | Con cinco filtros opcionales, Postgres no puede tipar un parámetro nulo suelto ("could not determine data type of parameter"), y `COALESCE` tampoco sirve porque `usuario_id` y `proyecto_id` **son** nulos en muchas filas: comparar una columna nula contra sí misma da NULL y esas filas desaparecerían del listado sin filtro. Con el criterio en Java, el filtro ausente simplemente no se agrega |
| 2026-09-20 | **La bitácora filtra por autor (`q`, texto parcial) y por `soloAdministradores`**, los dos resueltos con una subconsulta sobre `usuario` | El registro mezcla 185 acciones de estudiantes y docentes con 141 de administración: sin recorte, buscar actividad administrativa es leer todo. La subconsulta hace falta porque `auditoria_log` guarda el id del autor y no una relación, para que una fila sobreviva al borrado de la cuenta. **`soloAdministradores` mira el rol de HOY**, no el que la persona tenía al ejecutar la acción: guardar el rol histórico en cada fila sería lo exacto, pero es otra migración y solo serviría hacia adelante — la pantalla lo dice cuando el filtro está activo |

---

## Deuda técnica y pendientes

Anota aquí lo que se dejó a medias para no olvidarlo.

- [x] ~~`token_revocado` crece sin límite~~ — **hecho el 2026-09-21, el mismo día que se anotó.** `PurgaTokensRevocados` (`@Scheduled`, cron diario de madrugada, configurable por `SAD_UCB_TOKENS_PURGA_CRON`) borra las filas cuyo `expira_en` ya pasó, con un borrado masivo (`@Modifying @Query`) y no un `deleteBy...` derivado, que cargaría cada fila para nada. Verificado contra la base de desarrollo real: 50 filas vencidas esperando la próxima corrida. Tres tests fijan lo que importa: que borre lo vencido, que **no** toque una revocación vigente (borrar de más le devolvería validez a un token que alguien cerró), y que correrla dos veces seguidas sea inofensivo (el cron puede solaparse)
- [x] ~~**Decidir si registro e invitaciones deben dejar de confirmar qué correos tienen cuenta**~~ — **decidido el 2026-09-21: se dejan como están, y la mitigación va en el despliegue.** (Planteado el 2026-09-16.) Al mirarlo de cerca resultó que la nota juntaba dos casos muy distintos. **Invitar** exige estar autenticado y ser miembro del proyecto (`@PreAuthorize esMiembro`), así que no es enumeración anónima, y el mensaje hace falta o las invitaciones fallarían en silencio. **Registrarse** sí es público, y ahí está la exposición real.
      
      **Por qué no se "arregla" reescribiendo el mensaje:** sin servicio de correo, avisarle a quien ya tiene cuenta y ocultárselo a quien enumera son objetivos contradictorios. Lo estándar es aceptar el registro y mandar un correo ("alguien intentó registrarse con tu dirección"), que es justo lo que no existe. Un mensaje vago degradaría la pantalla sin cerrar nada: el 409 se sigue distinguiendo del 400 de validación. La única mitigación real es **limitar intentos por IP**, y eso pertenece a la capa de infraestructura (Cloud Run, balanceador), no al código de la aplicación — meterlo acá ahora complicaría los 297 tests, que hacen login constantemente, para proteger un sistema que todavía no está desplegado. **Queda como tarea del despliegue**, anotada en el Sprint 8.
      
      Vale decir en la defensa que el caso que más importa **ya está bien resuelto**: `POST /auth/login` responde "Email o contraseña incorrectos" tanto si el correo no existe como si la contraseña es incorrecta.
- [x] ~~**La tabla `mpa` del baseline quedó sin uso**~~ — **borrada el 2026-09-21** (`V23__eliminar_tabla_mpa.sql`, `DROP TABLE mpa`). Confirmado antes de borrar que ninguna clase la mapea y que sus 6 filas no aportaban nada que `fase.estado` no reconstruya. Verificado contra la base de desarrollo real (no solo Testcontainers): Flyway aplicó la V23 sin errores, la tabla ya no existe (`to_regclass('public.mpa')` da `NULL`), y el backend arrancó sano. 297 tests
- [x] ~~Los errores de Bean Validation salen con el mensaje por defecto en inglés~~ — **corregido el 2026-09-21** (`config/ValidacionConfig.java`). El diagnóstico original estaba incompleto y por eso convenía mirarlo antes de traducir nada: Hibernate Validator **sí trae los mensajes en español**, pero elige el idioma según el header `Accept-Language` de quien llama, con el idioma de la JVM como respaldo. O sea que la misma petición devolvía "el tamaño debe estar entre 0 y 200" o "size must be between 0 and 200" según el navegador, y en una máquina de desarrollo en español parecía que todo estaba bien — en Cloud Run, que arranca en inglés, habría salido en inglés siempre. Se fija el idioma con un `MessageInterpolator` que ignora el locale del pedido: un solo lugar, y cubre también las restricciones que se agreguen después. El formato `campo: mensaje` separado por `;` **no cambió** — el frontend lo sigue parseando igual. Fijado por `ErroresDeSpringMvcTest.losMensajesDeValidacionSonSiempreEnEspanol`, que manda `Accept-Language: en-US` a propósito, porque sin ese header el test pasaría aun con el defecto presente.
- [x] ~~Validar todo el `pom.xml` contra Maven Central~~ — resuelto 2026-08-31: las 5 dependencias con versión fijada a mano (`springdoc-openapi-starter-webmvc-ui:3.1.0`, `jjwt-*:0.12.6`, `google-cloud-storage:2.42.0`, `poi-ooxml:5.4.0`, `caffeine:3.1.8`) existen y son resolubles — confirmado contra `repo1.maven.org/.../maven-metadata.xml` de cada una. El resto no tiene versión propia (la gestiona el BOM de `spring-boot-starter-parent:4.1.0`). Gaps frente a la última versión real: springdoc al día; jjwt/poi/caffeine un minor atrás; `google-cloud-storage` bastante atrás (2.42.0 vs 2.72.0, pero nunca se probó contra un bucket real, ver el ítem de deuda técnica de GCS). Decisión: no actualizar sin una razón concreta — todo funciona y está probado con las versiones actuales, y subir de versión cerca del deadline es riesgo sin beneficio claro
- [x] ~~Definir la escala de nota en `evaluacion`~~ — resuelto 2026-08-28 (escala 0-100) e implementado en el Sprint 7A: migración `V5` amplía `nota` a `NUMERIC(5,2)` y agrega el `CHECK`
- [x] ~~Confirmar con el Dr. Mendoza la fórmula del intervalo de muestreo~~ — resuelto 2026-08-26 analizando tres Excel reales de la cátedra (dos casos prácticos de MUM + un ejemplo de ranking aleatorio); ver detalle en la sección del Sprint 6 arriba
- [x] ~~Confirmar la regla de redondeo de la materialidad~~ — resuelto 2026-08-25 analizando el Excel real del usuario: no es una fórmula, es entrada manual del auditor (ver tabla de decisiones)
- [ ] Definir cómo se paga/factura la API de Gemini antes del sprint final de IA (Google Cloud, pero el método de pago todavía no está resuelto)
- [x] ~~Definir cómo se calcula el "Progreso %" de cada fase padre~~ — resuelto 2026-09-03: pasó de `% de sub-fases APROBADO` a `% de sub-fases con estado != null` (ya pasaron por PREPARADO al menos una vez) — el mockup mostraba 100% junto a "En revisión", imposible si midiera aprobación. Ver `HANDOFF.md` §14.3 y la tabla de decisiones
- [x] ~~Límites de miembros por proyecto~~ — resuelto 2026-09-03: sin máximo, sin mínimo en la creación (para no chocar con crear-solo-e-invitar-después), pero guard nuevo (`BalanceMinimoRolException`) que no deja quitar/degradar al último revisor o al último operativo de un proyecto que ya llegó a tener ambos. Ver `HANDOFF.md` §14.9
- [x] ~~Confirmar si un revisor puede "desaprobar" una fase ya aprobada~~ — resuelto por decisión del usuario en Sprint 3: `APROBADO` es terminal, sin endpoint de desaprobar
- [x] ~~El desbloqueo secuencial de fases fue eliminado por pedido del usuario (Sprint 3) — esto contradice `HANDOFF.md` §6 regla 5 y probablemente valga la pena mencionarlo explícitamente en la documentación de tesis como una decisión de diseño post-defensa, no un error~~ — cerrado 2026-09-03: no era deuda técnica de código (el backend ya implementa esto bien y ya está documentado como desviación deliberada en `HANDOFF.md` §6 regla 5). Quedaba solo el recordatorio de mencionarlo en el documento de tesis — a cargo del usuario, no del código
- [ ] **Limitar intentos por IP en los endpoints públicos de `/auth` al desplegar** (anotado 2026-09-21, al cerrar lo de la enumeración de correos). `POST /auth/register`, `/auth/login` y `/auth/refresh` son `permitAll`, y hoy **nada limita cuántas veces se pueden llamar**. Eso es lo que hace practicable enumerar correos en el registro (ver la decisión de esa deuda, arriba) y, peor, probar contraseñas a lo bruto en el login. Va en la capa de infraestructura —Cloud Run, balanceador o Cloud Armor— y no en código de la aplicación: un filtro propio complicaría la suite de tests, que hace login constantemente, y un limitador en memoria no sirve con más de una instancia. **Es tarea del despliegue, no de desarrollo**, pero conviene no llegar a producción sin ella.
- [ ] No hay proyecto de GCP ni credenciales todavía — `GcsStorageService` existe pero nunca se probó contra un bucket real. Cuando exista el proyecto, cambiar `sad-ucb.storage.tipo=gcs` y probar de verdad las signed URLs (nunca se ejecutó ese código, solo se revisó)
- [x] ~~`riesgo` no tiene bloqueo optimista~~ — resuelto 2026-08-31: migración `V7__riesgo_actualizado_en.sql` agrega `actualizado_en`, `@Version` en `Riesgo.java` igual al resto de las entidades de contenido
- [ ] El mapa de calor no tiene bandas de color definidas por ninguna norma ni documento — queda como decisión visual del frontend. Si el Dr. Mendoza pide una clasificación formal "bajo/moderado/alto" más adelante, es un cambio aislado del frontend, no del backend
- [x] ~~`MultipartFile.getBytes()` se llama dos veces en `MuestreoService.subirPoblacion`~~ — resuelto 2026-09-03: `EvidenciaService` gana un overload `subir(byte[] contenido, String nombreArchivo, String tipoMime, ...)` (la lógica común de armar la ruta/guardar la fila se extrajo a un `private guardar(...)` compartido con el `subir(MultipartFile, ...)` de siempre); `MuestreoService.subirPoblacion` ahora lee el archivo una sola vez (`leerBytes`) y pasa esos mismos bytes tanto al parser como a `EvidenciaService`
- [x] ~~Sprint 7B (generación del borrador del MPA en `.docx`) bloqueado~~ — resuelto 2026-09-01: no hacía falta una plantilla en blanco con marcadores, se construye programáticamente con POI XWPF a partir de la estructura de dos MPA reales que el usuario proporcionó (ver la sección histórica del Sprint 7B)
- [x] ~~`Dockerfile` y CI~~ — resuelto 2026-09-01 (parte del Sprint 8 sin GCP, ver nota de sesión más abajo): imagen multi-stage + `.github/workflows/ci.yaml` (tests + smoke test de la imagen real). Verificado en local **y** confirmado corriendo en GitHub Actions de verdad (ambos jobs en verde, gracias al paso `chmod +x mvnw` agregado al propio workflow). Falta el despliegue real a Cloud Run (ver ítem de GCP abajo, sigue pendiente)
- [x] ~~`mvnw` sin bit ejecutable commiteado en git~~ — resuelto 2026-09-01, al cuarto intento: los primeros tres (`git update-index --chmod=+x` seguido de un commit desde una herramienta gráfica) perdían el cambio porque un mode-only change sin diff de contenido no siempre sobrevive a un commit hecho desde la UI de VS Code. Se resolvió corriendo `git update-index --chmod=+x mvnw` y `git commit` en la misma sesión de terminal (commit `1483cef`) — confirmado `100755` con `git ls-tree HEAD mvnw`
- [x] ~~`-Duser.timezone=UTC` recomendado en `HANDOFF.md` §13 nunca se configuró~~ — resuelto 2026-09-01: se agregó al `ENTRYPOINT` del `Dockerfile` (único lugar que aplica consistente en cualquier entorno), verificado con los timestamps `Z` de los logs del contenedor
- [x] ~~`diccionario_documento` no tiene columna de tipo MIME~~ — resuelto 2026-08-31: migración `V8__diccionario_documento_tipo_mime.sql` agrega `tipo_mime` (nullable, sin backfill); `DiccionarioDocumentoService` lo guarda al subir un `DOCUMENTO` y lo prefiere sobre `MIME_POR_EXTENSION`, que se mantiene solo como fallback para filas legacy
- [x] ~~Sistema de invitaciones a proyecto~~ — resuelto 2026-09-03: módulo nuevo `invitacion` (`InvitacionProyecto`, migración `V9__invitacion_proyecto.sql`, `POST/GET /proyectos/{id}/invitaciones`, `GET /invitaciones` propias, `POST /invitaciones/{id}/aceptar|rechazar`), más el guard del último miembro en `ProyectoService.eliminarMiembro`. Detalle completo en la nota de sesión de abajo y en `HANDOFF.md`
- [ ] **Pruebas unitarias del backend (Mockito puro, sin `@SpringBootTest`)** — anotado 2026-09-03: la rúbrica de la tesis pide 4 categorías (unitarias, integración, regresión, usabilidad). Hoy los 125 tests existentes son **todos de integración** (`@SpringBootTest` + `MockMvc` + Testcontainers, ninguno con una clase aislada + mocks). Regresión ya está cubierta de facto (la suite corre entera en cada push/PR vía `ci.yaml`) y usabilidad no aplica al backend (es frontend, con personas reales). Si la rúbrica exige unitarias como categoría separada, falta ese set nuevo — independiente de IA/GCP, se puede hacer cuando se decida
- [x] ~~Período académico del proyecto~~ — resuelto 2026-09-04: columna `proyecto.periodo` (`VARCHAR(10)`, migración `V10__proyecto_periodo.sql`), formato fijo `AAAA-N` (`N ∈ {1,2}`) validado en un `CHECK` de la base **y** en `@Pattern` del DTO — decisión de formato explicada abajo, en "Notas de la última sesión". Nullable en la base (proyectos previos sin cohorte), obligatorio en `ProyectoCreateRequest` (`@NotBlank @Pattern`), opcional en `ProyectoUpdateRequest` (para no bloquear la edición de uno legado). Tercer filtro en `GET /proyectos` (comparación exacta, no parcial), sumado a las mismas dos consultas separadas del filtro de `q`/`estado` — mismo cuidado de seguridad de esa tarea, sin excepción. Endpoint nuevo `GET /proyectos/periodos` (valores distintos, descendente, sin nulos, mismo autoscoping por rol). Detalle completo en la nota de sesión de abajo
- [x] ~~Búsqueda y filtro por estado en `GET /proyectos`~~ — resuelto 2026-09-04, mismo pedido y mismo motivo que `GET /usuarios` (29 proyectos ya son 3 páginas, y crece cada semestre): `q` (nombre o razonSocial, parcial, case-insensitive — mismo nombre de parámetro y semántica que en usuarios) y `estado` (`EstadoProyecto`). **Punto de seguridad explícito en el pedido**: `ProyectoService.listar` se bifurca por rol (SUPERADMIN ve todos, el resto solo sus proyectos vía membresía) — se implementó con **dos consultas separadas** (`ProyectoRepository.buscar`/`buscarPorMiembro`), nunca una sola query con el scoping de membresía condicionado a un parámetro nulo, para que un filtro mal escrito no pueda filtrar proyectos ajenos. Mismo criterio que en usuarios sobre acentos (no se resuelven) y sobre el patrón `%texto%` armado en Java (evita el mismo bug de `lower(bytea)` de Postgres). Detalle completo en la nota de sesión de abajo
- [x] ~~Búsqueda y filtro por estado en `GET /usuarios`~~ — resuelto 2026-09-04, a pedido del frontend (Figura 27, ~40 cuentas ya incómodas de recorrer página por página): dos query params opcionales, `q` (texto libre, parcial, case-insensitive, nombre **o** email) y `activo` (Boolean), filtrados en la consulta (`UsuarioRepository.buscar`) para que `totalElements`/`totalPages` reflejen el total filtrado, no el de toda la tabla. **Decisión sobre acentos, tomada explícitamente y documentada para que no se descubra como bug más adelante**: se eligió **no** resolverlos ("Perez" no encuentra a "Pérez") en vez de habilitar la extensión `unaccent` de Postgres — esa alternativa exige una migración Flyway (`CREATE EXTENSION`) más un índice funcional (`unaccent(lower(...))`) para rendir, desproporcionado para una búsqueda administrativa sobre ~40 filas que hoy ni siquiera necesita índice (un `LIKE` sin índice sobre esa cantidad de filas es instantáneo). Si el padrón de usuarios crece mucho o el hallazgo se vuelve una queja real en la defensa/uso, es una migración aditiva más adelante, mismo patrón que las demás (`V2`-`V9`) — no un cambio de arquitectura. Detalle completo, incluido un bug real de Postgres/Hibernate encontrado en el camino, en la nota de sesión de abajo
- [x] ~~Política de contraseña real en el backend~~ — resuelto 2026-09-04, a pedido del frontend: hasta ahora la exigencia de letra+número solo vivía en `sad-ucb-frontend/src/schemas/auth.ts`, cualquiera que llamara la API directo podía registrarse con `12345678`. Anotación propia `@PasswordSegura` (`modules/seguridad/validation/`) aplicada en `RegisterRequest.password` y `UsuarioCreateRequest.password` — 8 a 72 caracteres (no 100, ver hallazgo abajo), letra + número, sin mayúsculas/símbolos obligatorios (NIST 800-63B). `LoginRequest` deliberadamente sin tocar. Detalle completo, incluido el bug real de bcrypt encontrado en el camino, en la nota de sesión de abajo
- [x] ~~Filtro opcional `faseId` en `GET /proyectos/{id}/evidencias`~~ — resuelto 2026-09-04, a pedido del frontend (`sad-ucb-frontend`): el bloque "Documentos de respaldo" (`contexto=OTRO`) vive en las 11 sub-fases, y sin este filtro el listado por proyecto devolvía todos los `OTRO` mezclados — el frontend recortaba en memoria (`soloDeLaFase` en `src/api/evidencias.ts`). Se agregó como tercer filtro opcional (junto a `contexto` y `cicloId`) en `EvidenciaRepository.buscar`, `EvidenciaService.listarPorProyecto` y `EvidenciaController`, sin validar que la fase pertenezca al proyecto del path (un `faseId` ajeno devuelve lista vacía, no error — el control de acceso real sigue siendo `esMiembro` del `@PreAuthorize`). Detalle completo en la nota de sesión de abajo
- [x] ~~Un SUPERADMIN puede dejar el sistema sin administrador~~ — resuelto 2026-09-07, reportado desde el frontend con evidencia de los tres caminos (verificados contra el backend corriendo con una cuenta descartable, no la real): `DELETE`/`PUT activo:false`/`PUT rolSistema:USUARIO` sobre la propia cuenta de un SUPERADMIN, los tres bloqueados con 409 (`AutoBloqueoSuperadminException`, mismo patrón que `UltimoMiembroException`). El bootstrap tampoco rescataba (`existsByRolSistema` no mira `activo`) — pasó a `existsByRolSistemaAndActivoTrue`. Sobre otra cuenta (incluido otro SUPERADMIN) sigue funcionando normal. Detalle de diseño completo (incluida la defensa en profundidad marcada explícitamente como no-la-regla-que-sostiene-la-invariante) en `HANDOFF.md` y en la nota de sesión de abajo
- [x] ~~`DELETE /proyectos/{id}` fallaba con 500 en cualquier proyecto con actividad~~ — resuelto 2026-09-07, mismo reporte: `notificacion`/`auditoria_log`/`rag_consulta_log` no tenían `ON DELETE` en el baseline (a diferencia de `proyecto_miembro`/`fase`/`evidencia`, que sí cascadeaban). Migración `V11__proyecto_delete_fk.sql` — `notificacion` CASCADE, `auditoria_log`/`rag_consulta_log` SET NULL (son trazabilidad, tienen que sobrevivir al borrado que auditan). De paso, decisión de negocio: proyecto con alguna fase `APROBADO` no se puede borrar (409) — es trabajo calificado. `ProyectoService.eliminar` gana `@Auditable`, que no tenía. Ver `HANDOFF.md` §10 y la nota de sesión
- [x] ~~La política de contraseña contaba caracteres donde bcrypt cuenta bytes~~ — resuelto 2026-09-07: `PasswordSeguraValidator` medía `password.length()` (UTF-16); el límite real de bcrypt es 72 bytes UTF-8. 71 "á" + 1 dígito son 72 caracteres pero 143 bytes — pasaba la validación y reventaba después con un 500 (`IllegalArgumentException`), el mismo caso que la anotación existía para evitar. Corregido comparando bytes UTF-8; Javadoc de `PasswordSegura` también corregido (decía "100 caracteres")
- [x] ~~No se podía filtrar los proyectos sin período~~ — resuelto 2026-09-07: `periodo=SIN_PERIODO`, valor centinela reservado que se traduce a `p.periodo IS NULL` en las dos consultas (`buscar`/`buscarPorMiembro`), mismo cuidado de no tocar el scoping por membresía que el resto de los filtros de esa familia
- [x] ~~En producción no había forma de crear ni recuperar el primer SUPERADMIN~~ — resuelto 2026-09-07: `AdminBootstrapRunner` dejó de ser sembrado de dev (`@Profile("dev")`, credenciales solo en `application-dev.yaml`) para ser un mecanismo de rescate ("break-glass") que corre en cualquier entorno. Detalle de diseño y el procedimiento operativo de tres pasos en la nota de sesión de abajo y en `HANDOFF.md`
- [x] ~~Tres mensajes de error en voseo (`AutoBloqueoSuperadminException`)~~ — resuelto 2026-09-07, mismo día del guard: los tres mensajes nuevos quedaron en voseo ("podés", "vos mismo") mientras el resto de la API está en tuteo — el frontend muestra el `detail` tal cual, así que se hubiera visto como dos registros de idioma distintos en la misma pantalla. Corregidos a tuteo; las dos cadenas idénticas (`eliminar` y `actualizar` con `activo:false`) se extrajeron a una constante (`UsuarioService.MENSAJE_AUTOBLOQUEO_DESACTIVAR`) para no tener que arreglar el texto dos veces. Convención anotada en `HANDOFF.md` §15 para que no se repita en un módulo futuro: tuteo en todo mensaje de cara al usuario, voseo solo en comentarios de código y documentación
- [x] ~~Nadie podía cambiar su propia contraseña~~ — resuelto 2026-09-07: `POST /auth/cambiar-password`, solo sobre la propia cuenta (id del token, nunca por parámetro). Invalida todas las sesiones abiertas del usuario vía un contador `tokenGeneracion` en `Usuario` (no una marca de tiempo — ver el porqué en la nota de sesión de abajo, evitó una ventana de carrera real). Detalle completo en `HANDOFF.md` §10 y en la nota de sesión
- [x] ~~El bloqueo optimista (`@Version`) de las 4 entidades de contenido no servía en la práctica~~ — resuelto 2026-09-07: existía desde Sprint 4 pero ningún `Request` mandaba la versión editada, así que nunca chocaba en un uso real (dos personas editando la misma sub-fase con minutos de diferencia se pisaban en silencio). Se agregó `version` a los 4 `Request`/`Response`, con el chequeo antes de escribir nada (incluidas las listas hijas). Detalle completo, incluido un bug real de precisión de timestamps encontrado en el camino, en `HANDOFF.md` §13 y en la nota de sesión
- [x] ~~`GET /proyectos/{id}/evaluaciones` no exigía revisor~~ — resuelto 2026-09-08, reportado con evidencia de impacto de privacidad real: cualquier miembro (incluido un operativo) podía leer las notas de todo el equipo. Pasó de `esMiembro` a `esRevisor`, igual que el `POST`
- [x] ~~`POST /proyectos/{id}/evaluaciones` con `usuarioId` inexistente daba 500~~ — resuelto 2026-09-08: `evaluacion.usuario_id` tiene FK sin `ON DELETE`, el insert reventaba con `DataIntegrityViolationException` sin controlar. Ahora valida existencia primero, 404 controlado
- [x] ~~`POST /diccionario` daba 500 en vez de 400 con multipart mal formado o `categoria` inválida~~ — resuelto 2026-09-08: tres excepciones estándar de Spring MVC (`HttpMediaTypeNotSupportedException`, `MissingServletRequestParameterException`, `MethodArgumentTypeMismatchException`) caían en el catch-all genérico de `GlobalExceptionHandler` porque esa clase no extiende `ResponseEntityExceptionHandler` — efecto colateral no visto del catch-all agregado el 7 de septiembre. Se agregaron los tres handlers, mapeados a 400
- [x] ~~El `Content-Disposition` de `/diccionario/{id}/download` bajaba el archivo sin extensión~~ — resuelto 2026-09-08: usaba el nombre visible del registro, no el del archivo real. Nueva columna `nombre_archivo_original` (migración `V14`) guarda el nombre del multipart al subir; la descarga usa su extensión. Filas viejas sin esa columna quedan igual que antes (sin extensión), no se rompió nada retroactivo
- [x] ~~`PUT /proyectos/{id}/miembros/{usuarioId}` no exigía revisor ni prohibía el auto-cambio~~ — resuelto 2026-09-08: pasó de `esMiembro` a `esRevisor` (igual que `POST`/`DELETE /proyectos/{id}`), y se agregó `CambioRolPropioException` (409) para que ni un revisor pueda cambiarse su propio rol — tiene que pedírselo a otro revisor
- [x] ~~No había forma de cancelar una invitación pendiente~~ — resuelto 2026-09-08: `DELETE /invitaciones/{id}`, mismo permiso que crearla (cualquier miembro del proyecto, no solo quien la mandó), 409 si ya fue respondida
- [x] ~~`materialidad.porcentaje_seleccionado`/`porcentaje_desempeno` no podían guardar porcentajes decimales~~ — resuelto 2026-09-09, reportado desde el frontend con evidencia numérica (1,5 % se guardaba como 2 %): columnas `NUMERIC(5,2)` para un valor que viaja en fracción, ampliadas a `NUMERIC(5,4)` (migración `V15`). De paso resolvió la inconsistencia de que `valorCalculado` (calculado del valor sin truncar) y el porcentaje persistido (truncado) contaban dos historias distintas
- [x] ~~`naturaleza_entidad.estructura_propiedad` era `VARCHAR(60)`~~ — resuelto 2026-09-09, mismo reporte: sus hermanas de la misma tabla ya eran `TEXT`. Migración `V16`
- [ ] **Servicio Python de IA — indexación de la base normativa** (anotado 2026-09-11): implementar `POST /ia/documentos/{documento_id}` (parte multipart `archivo`; extraer el texto de PDF/DOCX, fragmentar, embeddings con un modelo multilingüe de 384 dimensiones, reemplazo atómico de los fragmentos de ese `documento_id`; responde `{fragmentos}`) y `DELETE /ia/documentos/{documento_id}` (`{eliminados}`, idempotente). Tiene que aceptar cuerpos con `Transfer-Encoding: chunked`, que es como los manda Spring (uvicorn los soporta). Contrato completo en `HANDOFF.md` §7
- [ ] **Despliegue de la IA** (anotado 2026-09-11): el timeout de petición de Cloud Run del backend y del servicio de IA tiene que superar `sad-ucb.ia.timeout-respuesta` (5 min). Si el servicio de IA exige IAM, agregar al `HttpIaClient` un interceptor que adjunte un ID token de la cuenta de servicio (`google-auth-library` ya viene con `google-cloud-storage`). Configurar `SAD_UCB_IA_URL`
- [x] ~~`DELETE /api/v1/usuarios/` (con barra final) respondía 500~~ — resuelto el 2026-09-11, a pedido del usuario:
  - **Causa:** no era el método. Desde Spring 6 la barra final ya no equivale a la ruta sin ella, así que `/usuarios/` no coincide con ningún endpoint y Spring la busca como recurso estático (`NoResourceFoundException`). Por eso cualquier ruta inexistente daba 500 a un usuario autenticado.
  - **Arreglo:** tres handlers de la misma familia que los del 2026-09-08:
    - `NoResourceFoundException` → 404 "Ruta inexistente";
    - `HttpRequestMethodNotSupportedException` → 405, con el encabezado `Allow`;
    - `HttpMessageNotReadableException` (JSON mal formado) → 400 "Cuerpo inválido".
  - **Verificación:** los tres casos daban 500, confirmado corriendo los tests antes del arreglo. Tests en `ErroresDeSpringMvcTest`.

Ver `HANDOFF.md` sección 14 para la lista completa de puntos abiertos con los tutores.

---

## Notas de la última sesión

_(Reemplaza esta sección al final de cada jornada de trabajo)_

**Sesiones 19-26 de agosto (resumen):** Sprints 0-5 completados y commiteados (`c700708`, `1548911`, `871fc56`, `193beeb`, `e3e43c5`, `87176c9`), cada uno con su propia ronda de planificación y decisiones confirmadas (ver las secciones históricas de cada sprint arriba y la tabla de decisiones). El 25 de agosto se resecuenció el proyecto (IA agrupada en un sprint final dedicado). El 26 de agosto, dos Excel reales de auditoría resolvieron `HANDOFF.md` §14.2 (materialidad) y se implementó el Sprint 5 completo (`materialidad` + `riesgo`, primer CRUD real del proyecto y primera columna `GENERATED ALWAYS` mapeada). Ese mismo día, ya cerrado el Sprint 5, se analizaron tres Excel más de la cátedra (SOBOCE, BEBA, y un ejemplo de ranking aleatorio) que resolvieron por completo `HANDOFF.md` §14.1 (fórmula del muestreo), dejando el Sprint 6 listo para planificar sin bloqueos. Detalle completo en el historial de git de este archivo si hace falta.

**Esta sesión (28 de agosto):** se retomó directamente en la planificación del Sprint 6 con la fórmula ya resuelta. Antes de entrar a `EnterPlanMode`, dos intercambios importantes con el usuario:
- Aclaró cómo funcionan las "partidas específicas" (saldos identificados como irregulares/anómalos por el auditor, examinados al 100% en vez de entrar al sorteo aleatorio) y confirmó que sin IA esa identificación es 100% manual — el usuario marca los elementos a mano vía `POST .../partidas-especificas`.
- Preguntó cómo maneja el sistema el dataset de población — confirmó que se importa vía Excel, y en el camino se detectó (mirando solo los encabezados del Excel real de BEBA, sin procesar las ~990 filas de datos) que los archivos reales no tienen layout fijo: hay filas de metadata antes del encabezado y columnas no contiguas. Esto se incorporó al diseño desde el inicio como un paso de vista previa (`POST .../poblacion/vista-previa`) para que el usuario indique fila de encabezado y mapeo de columnas antes de importar.
- Consultó (para dejar anotado, no para implementar todavía) cómo enmascarar datos sensibles antes de mandarlos a la IA/Gemini más adelante — se documentó como decisión de diseño para el futuro sprint de IA (tokenización reversible en este backend, no en el microservicio Python), ver tabla de decisiones y memoria persistente.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó el Sprint 6 completo: módulo `muestreo` nuevo (`Muestreo` upsert + `PoblacionElemento` + `MuestreoElemento`), parser de Excel con POI (`PoblacionExcelParser`, vista previa + parseo con mapeo), y el algoritmo de selección sistemática por intervalo monetario (primera selección aleatoria real del proyecto). Durante la revisión del plan, el usuario aclaró su razón para que `confirmar` sea solo validación (dejar la puerta abierta a reconfigurar tras la futura IA) y confirmó que todos los endpoints de fase (Sprints 4-6) están protegidos por membresía específica del proyecto (`esMiembroDeFase`), no solo por estar logueado.

75/75 tests pasando (14 nuevos), verificados con `mvn clean test` desde cero — incluye un `.xlsx` armado en memoria con POI imitando el layout no contiguo real, y un test que prueba la deduplicación de un elemento cuyo saldo cubre varias posiciones de muestreo (comportamiento correcto de MUM). Verificación manual completa con `curl` contra la app real: se generó un Excel real con un script POI standalone (compilado contra el classpath de Maven), y se corrió el flujo completo de punta a punta (vista previa → importar con mapeo → marcar partida específica → configurar cuestionario → ejecutar → resultado → confirmar), confirmando intervalo=500.00 y tamaño=20 contra el cálculo a mano, la evidencia guardada (`contexto=POBLACION_MUESTREO`), y que `confirmar` efectivamente no tocó `fase.estado`.

Docker Desktop se cayó entre turnos de esta sesión (patrón ya conocido, documentado en memoria) — se reinició sin problemas antes de correr los tests.

La base de Docker Compose queda corriendo (`docker compose up -d`) para la siguiente sesión; la app quedó detenida. El usuario hizo el commit del Sprint 6 manualmente (`d0018fc`, mensaje `muestreo de auditoria`), incluidos los tres Excel de referencia y la documentación de tests de todos los sprints.

**Esta sesión (31 de agosto):** antes de planificar el Sprint 7 completo, se detectó que solo una pieza dependía de un documento externo todavía sin llegar (la plantilla del `.docx` del MPA) — el resto (hallazgos, diccionario, evaluación, estado/subida del MPA) no tenía ningún bloqueo real. El usuario decidió dividir el sprint en 7A (esto) y 7B (generación del `.docx`, después), mismo espíritu que el resecuenciamiento de la IA.

Durante la conversación de diseño del diccionario (antes de planificar formalmente), el usuario pidió que el frontend pudiera separar el contenido en secciones — eso llevó a rediseñar `categoria` de 3 valores (`PLANTILLA`/`NORMATIVA`/`VIDEO`) a un esquema más simple de 2 (`DOCUMENTO`/`VIDEO`, tipo de render) más una columna `descripcion` libre, y después a la decisión de que los videos sean siempre un enlace externo (nunca se sube el archivo, por el problema real de tamaño).

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó el Sprint 7A completo: `hallazgo` (CRUD real, un hop más corto que `riesgo`), `diccionario` (con el diseño DOCUMENTO/VIDEO ya acordado, subiendo directo por `StorageService` en vez de por `evidencia`, que no admite filas sin proyecto), `evaluacion` (upsert por proyecto+usuario, `esRevisor`), y `mpa` (estado + subida de final/programas, sin el `.docx`). En el camino se encontró y resolvió con el usuario un conflicto real de esquema: `evaluacion.nota` era `NUMERIC(4,2)` (máximo 99.99) pero la escala acordada es 0-100 — se amplió a `NUMERIC(5,2)` vía migración antes de escribir el `CHECK`, evitando que una nota perfecta rompiera la validación.

97/97 tests pasando (22 nuevos), verificados con `mvn clean test` desde cero. Verificación manual completa con `curl` contra la app real: documento real subido y descargado byte a byte, video con enlace externo, un usuario normal confirmado que no puede escribir en el diccionario (solo SUPERADMIN), hallazgo creado por un miembro cualquiera, evaluación con nota 100 exacta aceptada y 150 rechazada, MPA final bloqueando automático mientras que el programa de auditoría no toca ese estado.

Docker Desktop se cayó de nuevo entre turnos de esta sesión (mismo patrón conocido) — se reinició sin problemas.

**Adenda (misma sesión, después del cierre del Sprint 7A, antes del commit):** la cátedra pidió que "Programas de auditoría" sea su propia sub-fase, separada del MPA — fase padre 5 pasó de 1 sub-fase (código `"5"`) a 2: `"5.1"` (Programas de auditoría) y `"5.2"` (Elaboración del MPA), 11 sub-fases en total. Como es "solo subida de archivos" (mismo criterio que cuestionarios/flujogramas, 3.1/3.2), no hizo falta ningún módulo nuevo: se sube directo con `POST /evidencias` (`contexto=PROGRAMA_AUDITORIA`) contra la fase 5.1. Esto dejó redundante el endpoint `POST /fases/{id}/programas-auditoria` que se había armado en el Sprint 7A como envoltorio de `mpa` — se sacó, junto con `MpaService.subirProgramaAuditoria`. Cambio solo en `FaseCatalogo.java` (catálogo hardcodeado en Java, no la tabla `fase` del esquema — sin migración). Se planificó (`EnterPlanMode`/`ExitPlanMode`) igual que cualquier otro cambio de esta envergadura. 96/96 tests (97 del Sprint 7A menos el test del endpoint eliminado, sin tests nuevos porque no hay módulo nuevo), verificado manual con `curl`: la fase padre 5 devuelve las dos sub-fases, el programa de auditoría se sube directo a 5.1 sin pasar por `mpa`, el endpoint viejo da 404, y `mpa/final` sigue funcionando igual en 5.2.

Al repasar en voz alta cómo funciona la subida de evidencias en todo el flujo, el usuario preguntó puntualmente si `flujograma` (fase 3.2) ya estaba soportado. Estaba (el enum `ContextoEvidencia.FLUJOGRAMA` y el valor `'flujograma'` del `CHECK` ya existían desde `V1__baseline.sql`, mismo código genérico que `CUESTIONARIO_CI`), pero ningún test lo ejercitaba con ese valor puntual — se agregó `EvidenciaControllerTest.subirFlujogramaConContextoEspecifico` para cerrar ese hueco de cobertura. 97/97 tests en total.

La base de Docker Compose queda corriendo para la siguiente sesión; la app quedó detenida. El usuario hizo el commit del Sprint 7A completo (incluida la división de la fase 5 y el test de flujograma) manualmente (`9b71290`, mensaje `hallazgos, diccionario, evaluacion, mpa y division de la fase 5`).

**Sesión nueva (31 de agosto, después del commit `9b71290`):** conversación exploratoria sobre el flujo del MPA (confirmó que el diseño ya contemplado — generar borrador, descargar, editar fuera del sistema, subir versión final — coincide con lo que pide el usuario) derivó en una pregunta sobre flujogramas: en una auditoría real se sube más de un flujograma y más de un cuestionario de control interno (uno por cada ciclo de negocio de la organización auditada — compras, ventas, nómina...), y hoy `evidencia` no tenía forma de distinguirlos más allá del nombre del archivo.

Se evaluaron dos diseños: título/descripción como texto libre en `evidencia`, vs. un catálogo de ciclos. Se descartó el texto libre porque no garantiza que el cuestionario y el flujograma del mismo ciclo usen exactamente el mismo nombre (p. ej. "Compras" vs. "Ciclo de Compras y Pagos") — sin eso, emparejarlos en la UI no es confiable. El usuario confirmó que quería el emparejamiento, pero **no obligatorio** (puede haber ciclos con solo cuestionario, solo flujograma, o ninguno todavía), y que el mismo problema aplica a cualquier otra fase con subida múltiple (EEFF, programas de auditoría), no solo cuestionarios/flujogramas.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó: módulo nuevo `ciclo` (`CicloAuditoria` — CRUD real proyecto-scoped, mismo molde que `hallazgo`: `GET/POST /proyectos/{id}/ciclos`, `PUT/DELETE /ciclos/{id}`, `esMiembro`/`esMiembroDeCiclo` nuevo en `ProyectoSecurity`, nombre único por proyecto vía `existsByProyectoIdAndNombre` → 409 si se repite); columna `evidencia.ciclo_id` (nullable, `ON DELETE SET NULL` — la opcionalidad en ambos sentidos sale gratis de ese constraint: borrar un ciclo no borra evidencia, solo la desetiqueta); `POST /evidencias` y `GET /proyectos/{id}/evidencias` ganaron un parámetro `cicloId` opcional (el segundo lo usa como filtro adicional, vía una query JPQL con `:param IS NULL OR campo = :param` que reemplazó los dos métodos de repositorio con/sin contexto). Migración `V6__ciclo_auditoria.sql`, aditiva.

105/105 tests pasando (8 nuevos: 6 de `CicloAuditoriaControllerTest` + 2 en `EvidenciaControllerTest` para el emparejamiento y el caso sin `cicloId`), verificados con `mvn clean test` desde cero. Verificación manual completa con `curl` contra la app real: se creó un ciclo "Compras", se subió un cuestionario (3.1) y un flujograma (3.2) con el mismo `cicloId`, `GET .../evidencias?cicloId=` devolvió ambos sin importar el contexto, se subió un tercer archivo sin `cicloId` (funcionó igual que siempre), se borró el ciclo y se confirmó que los tres archivos siguen existiendo (el par emparejado quedó con `cicloId=null`, exactamente el comportamiento no-obligatorio pedido).

`HANDOFF.md` actualizado (tabla de endpoints de evidencia + tabla nueva de ciclos, con nota `[ACTUALIZACIÓN — 2026-08-31]`).

El usuario hizo el commit de este cambio (`2d6ddf6`, mensaje `ciclos de auditoria: emparejar cuestionarios y flujogramas por ciclo de negocio`).

**Misma sesión, después del commit de ciclos:** preguntó si había algo que se pudiera avanzar mientras seguía sin llegar la plantilla del MPA. De la lista de deuda técnica se identificaron tres pendientes sin bloqueo externo (a diferencia del `.docx`, Gemini o GCS): `riesgo` sin `@Version`, `diccionario_documento` sin columna de MIME, y `pom.xml` sin validar contra Maven Central. Se priorizó la de `riesgo` por ser la de mayor impacto real (inconsistencia de datos, no solo housekeeping).

Se planificó (`EnterPlanMode`/`ExitPlanMode`, sin agentes de exploración — el patrón ya estaba resuelto en el propio código de `materialidad`) e implementó: migración `V7__riesgo_actualizado_en.sql` (agrega `actualizado_en TIMESTAMPTZ NOT NULL DEFAULT now()`), `@Version` en `Riesgo.java` mapeado sobre esa columna, mismo patrón exacto que `Materialidad.java`. No hizo falta tocar `RiesgoService` — ya recargaba la entidad fresca en cada request antes de guardar, que es lo único necesario para que el chequeo de versión detecte una escritura concurrente entre dos requests HTTP separados. Tampoco `GlobalExceptionHandler` — `OptimisticLockingFailureException` ya se traducía a 409 genéricamente desde Sprint 4.

106/106 tests pasando (1 nuevo: `RiesgoControllerTest.bloqueoOptimistaRechazaLaSegundaEscrituraConcurrente`, mismo patrón que el test equivalente de `MaterialidadControllerTest` pero cargando dos copias vía `riesgoRepository.findById` en vez de `findByFaseId`), verificado con `mvn clean test` desde cero. Verificación manual: se confirmó que la migración `V7` se aplica sola sobre la base de Docker Compose y que crear un riesgo sigue funcionando igual que antes — la detección del conflicto en sí no se puede probar por `curl` sin dos procesos concurrentes reales, así que esa parte queda cubierta solo por el test de integración (mismo criterio que se usó para `materialidad`).

**Misma sesión, después del fix de `riesgo`:** el usuario preguntó qué es una "columna de MIME" (aclarado en la conversación: el `Content-Type` que manda el navegador al subir un archivo, usado para que la descarga indique el tipo real en vez de que el cliente tenga que adivinarlo) y, entendido el problema, pidió agregarlo a `diccionario_documento`.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó: migración `V8__diccionario_documento_tipo_mime.sql` (agrega `tipo_mime VARCHAR(100)`, nullable, sin backfill — las filas ya existentes y las de categoría `VIDEO` quedan en `NULL`); `DiccionarioDocumento.java` gana el campo; `DiccionarioDocumentoService.subir()` lo guarda desde `archivo.getContentType()` para `DOCUMENTO` (igual que `EvidenciaService`); `descargar()` lo prefiere sobre `MIME_POR_EXTENSION`, que se mantiene como fallback solo para filas legacy en vez de forzar una migración de datos.

107/107 tests pasando (1 nuevo: `DiccionarioControllerTest.descargaUsaElMimeRealNoElAdivinadoPorExtension`, sube un archivo llamado `plantilla.docx` con `contentType=application/pdf` a propósito y verifica que la descarga devuelve `Content-Type: application/pdf`, el real — es la única forma de probar que ya no está adivinando por la extensión). Verificado con `mvn clean test` desde cero. Verificación manual con `curl` contra la app real (usuario `admin@ucb.edu.bo` del bootstrap): mismo caso — subido como `plantilla.docx`/`application/pdf`, la descarga devolvió `Content-Type: application/pdf` en el header real.

**Misma sesión, después del fix del diccionario:** se cerró el último ítem de deuda técnica sin bloqueo externo — validar `pom.xml` contra Maven Central. No fue una tarea de código: se confirmó contra `repo1.maven.org` que las 5 dependencias con versión fijada a mano (`springdoc-openapi-starter-webmvc-ui`, `jjwt-api/impl/jackson`, `google-cloud-storage`, `poi-ooxml`, `caffeine`) existen de verdad y son resolubles (lo cual ya estaba implícitamente probado por cada `mvn clean test` exitoso de la sesión, pero no confirmado explícitamente contra el índice). Se documentaron los gaps de versión frente a la última disponible (`google-cloud-storage` es la más atrasada, 2.42.0 vs 2.72.0) y se decidió no actualizar nada sin una razón concreta — todo funciona y está probado, y subir versiones cerca del deadline de noviembre es riesgo sin beneficio claro. Sin tests nuevos (no hubo cambio de código).

**Misma sesión, después de agotar la deuda técnica:** el usuario preguntó si le faltaba algo más para el Sprint 7B. En vez de esperar más, proporcionó dos MPA reales (`0203_5-plan-de-auditoria-financiera.docx`, un plan corto y directo, y `0202_2021_estrategia_global_plan.pdf`, una tesis de 65 páginas cuyo tramo aplicado —págs. 38-60— es un "Memorando de Planeación" mucho más completo). Se extrajo el texto de ambos (`pdftotext` para el PDF, zipfile+XML del `document.xml` interno para el `.docx`, ya que no hay `python-docx`/`pdfplumber` instalados) y se analizó la estructura real.

De ahí salieron, en conversación con el usuario, las decisiones que resolvieron el bloqueo original del Sprint 7B (no hacía falta una plantilla en blanco con marcadores — ver la sección histórica del Sprint 7B arriba para el detalle completo): estructura del documento sección por sección, fuente de la tabla de equipo (`equipo_encargo` + nota fija, no comparación automática contra `proyecto_miembro`), y decisión de no persistir el borrador como evidencia.

Se planificó (`EnterPlanMode`/`ExitPlanMode`, con exploración directa de las entidades/repositorios de cada fase en vez de agentes — ya se conocía el terreno) e implementó el Sprint 7B completo. 109/109 tests pasando (2 nuevos). Verificación manual con `curl` contra la app real, incluida la descarga del `.docx` real y su inspección con la misma técnica de extracción usada para analizar los ejemplos — encontró y corrigió en el camino el detalle de la fila de materialidad con placeholder faltante (ver Definition of Done del Sprint 7B).

Docker Desktop se cayó de nuevo entre turnos de esta sesión (mismo patrón conocido, ya documentado en memoria) — se reinició sin problemas antes de cada ronda de tests/verificación.

El usuario hizo los commits restantes: `6a5bda5` (`riesgo y diccionario: bloqueo optimista y tipo mime real` — cubre también la documentación de la validación del `pom.xml`) y `a48c6d4` (`MPA` — Sprint 7B completo, con los dos documentos de referencia incluidos).

**Misma sesión, después de cerrar el Sprint 7B:** el usuario preguntó por el Sprint 8 ("Hardening") de `HANDOFF.md` §12, que no se había mencionado. Se le explicó que involucra cuatro frentes (Cloud Run, GCS real, tests, documentación/pruebas con usuarios) y que nada de eso se había tocado — ni siquiera lo básico (`HANDOFF.md` recomendaba desplegar desde el Sprint 1, no se hizo, todo el desarrollo fue local contra Docker Compose).

El usuario explicó que no tiene resuelta la cotización ni el método de pago de GCP (por eso se arrancó sin Google Cloud desde el principio) y planteó una estrategia: avanzar el frontend contra el backend actual mientras tanto, y dejar un sprint grande final que junte IA + Cloud una vez exista la cuenta. Se le dio una opinión considerando varias alternativas: la estrategia general es sólida (mismo patrón que ya funcionó con el resecuenciamiento de la IA y la división 7A/7B — no bloquear por algo externo), reforzada porque el backend está diseñado para que el frontend no tenga que rehacer nada después (`StorageService` abstrae local/GCS bajo el mismo contrato REST, el contrato de IA solo agrega endpoints nuevos). Se sugirieron dos ajustes: adelantar `Dockerfile`/CI ahora mismo (no depende de GCP) para achicar el sprint final, y no tratar "IA + Cloud" como un bloque indivisible sino desplegar primero lo ya construido y recién después construir la IA encima, para no mezclar dos riesgos independientes al final del proyecto. El usuario aceptó y pidió arrancar con la infraestructura.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó: `Dockerfile` multi-stage (`eclipse-temurin:21-jdk` para build, `eclipse-temurin:21-jre` para runtime, usuario no-root, `-Duser.timezone=UTC` en el `ENTRYPOINT` — recomendación de `HANDOFF.md` §13 que nunca se había configurado en ningún lado), `.dockerignore`, y `.github/workflows/ci.yaml` con dos jobs: `test` (corre los 109 tests con Testcontainers, igual que en local) y `docker-build-smoke-test` (construye la imagen y la corre de verdad contra un Postgres de servicio, sin el perfil `dev`, solo con variables de entorno — prueba el escenario real de producción, no solo que "compila"). Se encontró en el camino que `mvnw` estaba trackeado en git sin el bit ejecutable (`100644`), lo que habría roto el build dentro del contenedor Linux — se agregó `chmod +x mvnw` explícito en el `Dockerfile` como fix.

En medio de la planificación, el usuario preguntó si el proyecto necesitaría un API Gateway. Se confirmó que no: el frontend solo habla con este backend (único punto público), el microservicio Python de IA es interno y se invoca server-to-server — un gateway sería sobre-ingeniería para dos servicios con un solo consumidor. Cuando se despliegue, el control de acceso al servicio interno se resuelve con ingress "internal" de Cloud Run o auth IAM, no con un gateway. Decisión anotada en la tabla de decisiones.

Verificación manual (sin GCP, todo local): `docker build` construyó la imagen sin errores; se corrió el contenedor contra la base de `docker-compose.yml` (misma red Docker, sin perfil `dev`, datasource solo por variables de entorno) y `/actuator/health` respondió `UP`; los logs del contenedor confirmaron el timezone UTC por los timestamps `Z`. El workflow de GitHub Actions no se pudo correr en vivo desde acá (necesita que el usuario haga push) — queda pendiente que lo confirme la primera vez que suba el commit.

**Misma sesión, después de la infra:** el usuario preguntó si con esto el backend ya está listo para conectarse con el frontend que van a empezar a desarrollar. Antes de responder que sí sin más, se revisó el código en busca de bloqueos reales — se encontró que **no había ninguna configuración de CORS** en ningún lado (`grep` de `Cors`/`@CrossOrigin` sin resultados). Sin esto, la primera llamada real desde un navegador (frontend en otro puerto/origen, ej. `localhost:5173`) fallaría aunque el backend respondiera bien — Spring Security no devuelve los headers `Access-Control-Allow-*` necesarios sin configurarlo explícitamente.

Se implementó: `CorsConfigurationSource` en `SecurityConfig.java` (bean `UrlBasedCorsConfigurationSource`, orígenes desde una property nueva `sad-ucb.cors.allowed-origins`, wireado al `SecurityFilterChain` vía `.cors(...)`), y la property en `application.yaml` con default de dev (`http://localhost:5173,http://localhost:3000,http://localhost:4200` — cubre Vite/CRA/Angular, ya que todavía no se sabe qué stack va a usar el frontend) sobreescribible por `SAD_UCB_CORS_ALLOWED_ORIGINS`, mismo patrón que `JWT_SECRET`/`SAD_UCB_STORAGE_TIPO`.

111/111 tests pasando (2 nuevos: `CorsConfigurationTest`, un preflight desde un origen permitido recibe `Access-Control-Allow-Origin`, uno no permitido no lo recibe). Verificado con `mvn clean test` desde cero. Verificación manual con `curl` simulando un preflight real de navegador (`OPTIONS` + headers `Origin`/`Access-Control-Request-Method`) contra la app real: origen permitido → `200` con los headers CORS correctos; origen no autorizado → `403`, sin los headers (el navegador bloquearía la llamada).

**Misma sesión, primer push real a GitHub Actions:** el usuario subió el commit y el job `test` falló: `./mvnw: Permission denied` (exit 126). Confirmaba exactamente el problema que ya se había anotado al planificar el `Dockerfile` — `mvnw` está trackeado en git con modo `100644` (no ejecutable). En el `Dockerfile` ya se había puesto `chmod +x mvnw` dentro del build, pero se pasó por alto que el job `test` de CI también invoca `./mvnw` directo, sin ese paso.

Se intentó corregir de raíz con `git update-index --chmod=+x mvnw` (deja `mvnw` como `100755` en el índice de git, no solo en el filesystem local), más un paso `chmod +x mvnw` explícito agregado al job `test` de `ci.yaml` como respaldo. Sin cambios de código Java.

El usuario hizo push y confirmó que el workflow corrió completo en GitHub Actions — ambos jobs (`test` y `docker-build-smoke-test`) pasaron en verde. **Corrección importante encontrada después, en el repaso pre-compact de esta misma sesión:** el cambio de modo de `mvnw` (`git update-index --chmod=+x`) **nunca llegó a un commit** — `git ls-tree HEAD mvnw` sigue mostrando `100644`. El pipeline pasó igual, pero únicamente gracias al paso `chmod +x mvnw` agregado al propio `ci.yaml` (ese sí quedó commiteado), que corrige el bit en tiempo de ejecución del runner — no por el modo del archivo en git. Esto significa que un `git clone` + `./mvnw` directo en Linux/Mac (fuera de CI o del `Dockerfile`, que también tiene su propio `chmod +x` interno) **seguiría fallando hoy** con el mismo "Permission denied". Se volvió a aplicar `git update-index --chmod=+x mvnw` en este repaso (confirmado `100755` en el índice) — **queda pendiente de commit, otra vez**; el mensaje de commit debería dejarlo explícito para no repetir la confusión (algo como `fix: mvnw ejecutable en git (el fix anterior no se había commiteado)`).

También en este repaso se generó `PARA_FRONTEND_CLAUDE.md` (raíz del repo, no es parte del backend en sí) — un `CLAUDE.md` completo para que el usuario lo copie a la raíz del repo del frontend (todavía sin crear, ubicación exacta sin definir más allá de "otra carpeta"). Cubre: stack cerrado (Vue.js, `HANDOFF.md` §2), ruta absoluta de este backend + instrucción de leer `HANDOFF.md`/`NEXT_STEPS.md` antes de trabajar, cómo levantar el backend en local, contrato de la API (auth, tokens, CORS, formato de error, la particularidad de que las descargas de archivo necesitan `fetch`+`Blob` por el header de auth), y forma general del dominio. Queda como archivo suelto en la raíz de este repo — el usuario decide si lo borra después de copiarlo o lo deja.

**Estado del proyecto en este punto:** casi nada backend pendiente de iniciativa propia, salvo el detalle del `mvnw` de arriba. Los tres frentes que siguen están todos fuera de este repo o bloqueados por algo externo:
- **Frontend** — arranca ahora, contra este backend tal como está (decisión del usuario, 2026-09-01), con `PARA_FRONTEND_CLAUDE.md` como puente de contexto. Cuando lo integren de verdad, puede aparecer algo puntual que ajustar acá (un endpoint que falte, un detalle de CORS con la URL real de dev que usen, etc.) — agregar esa URL a `SAD_UCB_CORS_ALLOWED_ORIGINS` si no coincide con los tres defaults ya cubiertos (5173/3000/4200).
- **Despliegue real a Cloud Run/GCS** — bloqueado por la cuenta de GCP (cotización/pago sin resolver).
- **Sprint 9 (IA)** — bloqueado por el método de pago de Gemini, y además decidido a propósito para después del despliegue (ver decisión de resecuenciamiento, 2026-08-25).

**Misma sesión, después de lo del frontend:** el usuario pidió actualizar `sad_ucb_postgresql.sql` y `sad_ucb_vertabelo.sql` (raíz del repo) para que reflejen el estado real de la base — habían quedado congelados como el diseño original (baseline), sin ninguna de las migraciones V2-V8 aplicadas encima. Se aclaró primero que esto no viola la regla de "`V1__baseline.sql` verbatim": esa regla protege el archivo de migración dentro de `src/main/resources/db/migration/` (Flyway valida su checksum), no estos dos documentos de diseño/referencia de la raíz, que no los lee ni Docker ni Flyway.

Se actualizaron ambos con los cambios exactos de las 7 migraciones (leídas una por una para no adivinar nada): tabla nueva `ciclo_auditoria` + `evidencia.ciclo_id` + `'materialidad'` en el `CHECK` de `evidencia.contexto` (V2, V6); 3 columnas de `materialidad` para el paso 2 de desempeño (V3); `diccionario_documento.categoria` reducida a `DOCUMENTO`/`VIDEO` + columnas `descripcion` y `tipo_mime` (V4, V8); `evaluacion.nota` ampliada a `NUMERIC(5,2)` con el `CHECK` de rango (V5); `riesgo.actualizado_en` (V7). Se agregó una nota al encabezado de ambos aclarando que ahora reflejan el estado actual, no el baseline histórico. Verificado con un diff cruzado entre los dos archivos (normalizando las dos diferencias ya conocidas — estilo de PK y `riesgo.puntuacion` generada vs. plana) para confirmar que quedaron estructuralmente idénticos entre sí, sin que se haya olvidado ningún cambio en uno de los dos.

También se aclaró (pregunta del usuario) que Docker no crea ninguna tabla — `docker-compose.yml` solo levanta un Postgres vacío. Quien crea las tablas es Flyway (integrado en Spring Boot), leyendo `src/main/resources/db/migration/` por convención de classpath (`classpath:db/migration`, sin ningún override en este proyecto), no estos dos archivos de la raíz.

El usuario hizo los commits restantes: `a3befc3` (`mvnw` — en realidad trajo `NEXT_STEPS.md`, `PARA_FRONTEND_CLAUDE.md` y los dos `.sql` actualizados, pero no el fix de `mvnw` en sí, por el problema de mode-only change explicado arriba) y `1483cef` (`fix: mvnw ejecutable en git` — este sí, corrido en terminal en vez de la UI de VS Code, confirmado `100755`).

Pendiente inmediato tras esa sesión: nada. Todo commiteado y verificado.

**Sesión nueva (1 de septiembre, después del compact):** el frontend (repo `sad-ucb-frontend`, ya creado por el usuario) pidió mockups y material de referencia para diseñar sus pantallas. Se ubicó `mockups.pdf` en `Downloads` — es el capítulo de maquetado de la tesis (Figuras 13-34, Moqups), cubre el flujo completo. Se detectó que la Figura 30-31 (evaluación de riesgos) solo muestra la matriz como tabla, sin el mapa de calor visual — se identificó `0105_Risk-Assessment-Spreadsheet.xlsm` (raíz del repo) como la referencia correcta (tiene una hoja "Heat Map" dedicada), junto con el contrato real de `GET /fases/{id}/riesgos/mapa-calor` (el backend no clasifica en bandas de color, es decisión del frontend).

El usuario pasó luego a diseñar la pantalla de flujogramas (3.2, sin figura propia en el mockup). En el camino se encontró que las Figuras 25-28 del mockup (cuestionario CI estructurado Sí/No/N-A + gestión de preguntas para superadmin) **no se llegaron a construir así** — 3.1 es, igual que 3.2, subida de archivos genérica (`ContextoEvidencia`), sin ningún `Cuestionario`/`Pregunta` en el código. Se armó una lista de elementos para 3.2 (selector de ciclo, zona de subida, listado con descarga/borrado, badge de emparejamiento) y se confirmó que ambas sub-fases deben compartir el mismo catálogo de `ciclo_auditoria` por proyecto — nunca uno separado por pantalla, porque eso rompería el propósito de `evidencia.ciclo_id`. También se confirmó (revisando `FaseService`) que no hay bloqueo de orden entre 3.1 y 3.2 — cada sub-fase transiciona independiente, así que el botón "+ Nuevo ciclo" debe estar en ambas pantallas, no solo en la primera. Se agregó una nota explícita para la UI en `HANDOFF.md`, sección de ciclos de auditoría.

El usuario preguntó por el formato aceptado para flujogramas — se corrigió una respuesta previa incorrecta ("sin restricción"): `EvidenciaService.validarArchivo()` sí valida contra una whitelist (`sad-ucb.storage.tipos-mime-permitidos`: PDF, PNG, JPEG, DOC/DOCX, XLS/XLSX, máx. 25MB), así que PNG/JPEG (foto del flujograma) sí están permitidos. Preguntó también, desde la perspectiva de auditor, si es práctica real incluir flujogramas en un MPA — se confirmó que sí (documentan el conocimiento del control interno, NIA 315).

Eso llevó a evaluar incrustar las imágenes directo en el `.docx` generado — técnicamente viable solo para PNG/JPEG vía `XWPFRun.addPicture(...)`, no para PDF/Word sin rasterizar (librería extra). El usuario decidió no complicarlo (no estaba formalizado en el documento de tesis) y pidió en cambio un apartado explícito en el borrador para que el usuario pegue/adjunte las imágenes a mano.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó: `MpaBorradorDatos.cantidadFlujogramas` (conteo) reemplazado por `List<FlujogramaAnexo>` (nombre de archivo + nombre de ciclo, nested record); `MpaBorradorService` resuelve el nombre del ciclo de cada flujograma vía `CicloAuditoriaRepository` (mapa `id→nombre`, `"sin ciclo asignado"` si no tiene); `MpaBorradorGenerator.controlInterno()` gana una subsección sin numerar "Anexo: Flujogramas de ciclos de negocio" — lista cada flujograma como checklist (`☐ archivo.png (ciclo: Ventas)`) con instrucción de pegar la imagen si es PNG/JPEG o adjuntarla aparte si es PDF/Word. No se tocó la numeración 8-11 de las secciones sugeridas.

111/111 tests pasando (sin tests nuevos — se enriquecieron los 2 existentes de `MpaControllerTest`: uno ahora sube un flujograma con ciclo y verifica que aparezca en el anexo, el otro verifica el mensaje de "no se subieron flujogramas todavía"), verificado con `mvn clean test` desde cero. Verificación manual con `curl` contra la app real (`docker compose up -d` + `mvn spring-boot:run -Dspring-boot.run.profiles=dev`): se creó un ciclo "Ventas", se subieron dos flujogramas (uno PNG con ese ciclo, uno PDF sin ciclo), se descargó el borrador y se inspeccionó `word/document.xml` directamente — el anexo apareció con ambos archivos, uno mostrando `(ciclo: Ventas)` y el otro `(ciclo: sin ciclo asignado)`, sin romper el resto del documento.

`HANDOFF.md` §13 actualizado con una nota `[ACTUALIZACIÓN — 2026-09-01]` explicando la decisión (se evaluó incrustar, se descartó, se optó por el anexo-checklist).

**Misma sesión, después del anexo de flujogramas:** conversación sobre permisos — se confirmó (revisando `ProyectoSecurity`/`EvidenciaController`) que cualquier miembro del proyecto puede descargar o borrar cualquier evidencia, sin importar quién la subió (`esMiembroDeEvidencia` solo chequea `esMiembro`, no compara contra `subidoPor`) — relevante para que un compañero pueda bajar el flujograma de otro y pegarlo en el MPA. Y se confirmó, revisando cada controller del proyecto, que todo endpoint que cuelga de un proyecto/fase/evidencia/riesgo/hallazgo/ciclo devuelve 403 a un no-miembro — las únicas excepciones (`ProyectoController.listar/crear`, `DashboardController`, `NotificacionController`, `DiccionarioController`, `UsuarioController`, `AuthController`) son casos que no aplican (autoscoped al usuario del token, catálogo global, o rol de sistema en vez de membresía de proyecto), no huecos de seguridad.

Se reiteró en texto (sin implementar todavía en Moqups, lo hace el usuario) cómo deberían quedar las pantallas 3.1 (Cuestionarios — reemplaza las Figuras 25-28 del mockup viejo, que mostraban un cuestionario estructurado Sí/No/N-A que nunca se construyó así) y 3.2 (Flujogramas, sin figura previa): mismo layout para ambas (selector de ciclo compartido, zona de subida, listado con descarga/borrado, badge de emparejamiento cruzado).

De ahí salió una pregunta sobre el mapa de calor de riesgos: el mockup actual (Fig 30) solo muestra la matriz de riesgos como tabla, nunca se puso dónde iría el mapa de calor visual, y el usuario ya le está pasando a el frontend el Excel de referencia (`0105_Risk-Assessment-Spreadsheet.xlsm`) para que sepa cómo se ve. Se recomendó ubicarlo en la misma pantalla de "Evaluación de riesgos" (4.3), debajo de la tabla — es una vista derivada de los mismos datos, no un paso aparte. El usuario preguntó si además debería poder descargarse como imagen para incluir en el MPA — confirmado que sí tiene sentido, y que la pieza que le faltaba al backend ya existía: `ContextoEvidencia.ANALISIS_RIESGO`, reservado en el enum desde el baseline pero nunca usado.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó el segundo anexo del borrador del MPA (mapa de calor), documentado arriba en "Adenda post-7B (2)". 111/111 tests pasando (sin tests nuevos — se enriquecieron los 2 existentes de `MpaControllerTest`), verificado con `mvn clean test` desde cero. Verificación manual con `curl` contra la app real: se subió una imagen con `contexto=ANALISIS_RIESGO` a la fase 4.3, se descargó el borrador y se confirmó que el anexo aparece justo después de la tabla de riesgos, antes de la sección 7.

Nota operativa de esta ronda de verificación: al reiniciar la app en segundo plano para probar, un proceso Java de una verificación anterior había quedado huérfano (el `taskkill` previo mató el proceso de Maven pero no el JVM hijo que este arranca por separado para `spring-boot:run`) y seguía ocupando el puerto 8080 con el código viejo — el segundo intento de levantar la app falló con "Port 8080 was already in use". Se identificó el PID real vía `ps -W` (columna `WINPID`, distinta del PID que usa `ps aux` por defecto en Git Bash) y se mató explícitamente antes de reintentar. Anotado por si se repite: en Git Bash, `taskkill //PID <valor de la primera columna de ps aux>` a veces apunta al proceso equivocado — conviene usar `ps -W` y tomar la columna `WINPID`.

`HANDOFF.md` §13 ampliado con la misma nota `[ACTUALIZACIÓN — 2026-09-01]` del anexo de flujogramas, agregando el párrafo del mapa de calor a continuación.

El usuario hizo el commit de ambos anexos del MPA (flujogramas y mapa de calor, en el mismo lote): `7a120e1` (`MPA v2`).

Pendiente inmediato tras esa sesión: nada. Todo commiteado y verificado. Retomar cuando el frontend siga avanzando con los mockups/Excel entregados, o cuando llegue la cuenta de GCP para el sprint grande final (Cloud + IA).

**Misma sesión, después de publicar el mockup de 3.1/3.2:** el usuario pidió rehacer **todos** los mockups del sistema (las 22 figuras del documento de tesis) con el mismo criterio — coherentes con el backend real, con anotaciones explicando el comportamiento esperado. Antes de dibujar nada se auditaron contra el código todos los DTOs/enums relevantes (seguridad, proyecto, conocimiento, alcance, riesgo, muestreo, diccionario, MPA), lo que encontró varias correcciones reales sobre el mockup original: "Alcances" (2.1) es un solo campo de texto, no una lista; "Entregables" (2.2) son 3 checkboxes fijos (`TipoEntregable`), no una lista libre; a "Materialidad" (4.1) le faltaba toda la tabla de materialidad de desempeño; "Carga de población" (4.2.1) se saltaba el paso de mapeo de columnas (la parte más importante del backend real, por los Excel irregulares del Sprint 6) — se separó en dos pantallas; "Estado" en Gestión de usuarios es Activo/Inactivo, no un proceso; y la Figura 28 (Gestión de preguntas CI) no tiene ningún respaldo en el backend — se dejó como nota explicando por qué, en vez de borrarla del documento sin avisar.

En el camino, revisando cómo se agregan miembros a un proyecto, se encontró un gap real: `POST /proyectos/{id}/miembros` pide `usuarioId`, pero `GET /usuarios` (la única forma de resolverlo) es SUPERADMIN-only — un miembro normal no tiene forma de buscar a un colega para invitarlo. El usuario preguntó cómo resolverlo y de paso planteó si debería existir "salir de un proyecto". Se recomendó (ver tabla de decisiones y deuda técnica): sistema de invitaciones por email con aceptar/rechazar (en vez de agregado directo), más un guard para no dejar un proyecto sin miembros al salir — "salir" en sí ya funciona hoy con el endpoint existente, solo le falta ese guard. El usuario confirmó la recomendación pero pidió **dejarla anotada para después, no implementarla ahora** — se prioriza terminar mockups/frontend primero.

Se armó un canvas de diseño nuevo (skill `design`) con las 22 pantallas — 20 nuevas más las 2 de Cuestionarios/Flujogramas de la sesión anterior — organizado en 6 páginas navegables, cada pantalla con su caja de nota amarilla explicando el endpoint/comportamiento real detrás. Después de publicar, se corrió una revisión en segundo plano (agente de solo lectura sobre los archivos de trabajo) que encontró y se corrigieron dos defectos reales: un texto roto en la nota de "Nuevo proyecto" (`{"{"}id{"}"}` en vez de `{id}`, un escape de JSX que no aplica en este formato) y el encabezado "Preparado/Revisado" faltante en 3 de las 4 pantallas de muestreo. Republicado con ambas correcciones.

El link del canvas es el mismo que se compartió al usuario en el mensaje anterior de esta sesión (no está en este archivo — recuperarlo con `Artifact` `action: "list"` si hace falta desde una sesión nueva).

**Sesión nueva (3 de septiembre):** el usuario preguntó si ahora sí quedó consistente el canvas — confirmado (ambos hallazgos de la revisión ya corregidos y republicados) — y de inmediato preguntó qué se iba a hacer con lo de las invitaciones que había quedado anotado para después. Se le devolvió la pregunta con `AskUserQuestion` (implementar ahora vs. anotar para después) y esta vez eligió **implementarlo ya**.

Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó el módulo `invitacion` completo, documentado arriba en "Completado". Antes de escribir código se releyeron los DTOs/repositorios reales (`ProyectoMiembroRepository`, `UsuarioRepository`, `NotificacionService`, `GlobalExceptionHandler`, `ProyectoSecurity`) para reusar los patrones exactos del resto del proyecto — mismo molde que el módulo `ciclo`. 122/122 tests pasando, verificados con `mvn clean test` desde cero.

Verificación manual con `curl` contra la app real, flujo completo: se registró un segundo usuario de prueba, se lo invitó por email desde el proyecto del admin, se confirmó 409 al invitar dos veces (pendiente duplicada) y 404 al invitar un email inexistente, se confirmó que la notificación le llegó al invitado, se aceptó la invitación y se verificó que ya podía ver el proyecto y aparecía en la lista de miembros con el rol propuesto. Para el guard: con 2 miembros se pudo sacar a uno sin problema, pero al intentar sacar al único que quedaba, 409 ("Último miembro").

En el camino se investigó una falsa alarma: el mensaje de la notificación se veía con acentos corruptos (`invitÃ³` en vez de `invitó`) en la salida de `curl` en la terminal. Se verificó a nivel de bytes en tres puntos — el valor crudo guardado en Postgres (`docker compose exec db psql`, perfecto), y los bytes crudos de la respuesta HTTP (`\xc3\xb3`, la codificación UTF-8 correcta de "ó") — confirmando que todo el pipeline (BD → JSON → HTTP) está bien. Lo que se veía mal era únicamente cómo Git Bash/la consola de Windows renderiza tildes al hacer `echo`/`print`, no un bug real. No se tocó nada de código por esto.

`HANDOFF.md` actualizado (tabla de Proyectos, nota `[ACTUALIZACIÓN — 2026-09-03]` con los 5 endpoints nuevos y el comportamiento del guard).

El usuario hizo el commit del módulo `invitacion` completo (migración, código, tests): `ac95118` (`Invitaciones a proyecto`) — verificado con `git show --stat` que trae exactamente los 20 archivos esperados (13 nuevos del módulo + las 5 excepciones + `HANDOFF.md`/`NEXT_STEPS.md`/`ProyectoService.java`/`ProyectoSecurity.java` modificados + los 2 archivos de test).

Después del commit, el usuario pidió actualizar 3 pantallas del canvas de mockups (Nuevo proyecto, Página principal del proyecto, Dashboard) que todavía hablaban del sistema de invitaciones como "recomendado, no implementado" — ya republicadas con el comportamiento real.

Pendiente inmediato: nada. Todo commiteado y verificado. Retomar cuando el frontend siga avanzando, cuando llegue la cuenta de GCP, o si se pide implementar algo más de lo que quedó en los mockups.

**Misma sesión, después de verificar el commit de invitaciones:** el usuario preguntó qué más de la deuda técnica se podía resolver sin depender de IA/GCP. Se repasó toda la lista (`NEXT_STEPS.md` + `HANDOFF.md` §14) y se separó en dos grupos: lo resoluble sin que el usuario decida nada (el doble `getBytes()` en `MuestreoService.subirPoblacion`, y una pregunta obsoleta de HANDOFF §14 sobre el campo "Conclusión" de los cuestionarios CI, que asumía el diseño estructurado viejo que nunca se construyó), y lo que sí necesita una decisión (fórmula del "Progreso %", límites de miembros por proyecto). El usuario pidió resolver los dos primeros.

Se corrigió `EvidenciaService`: el `subir(MultipartFile, ...)` de siempre ahora delega a un `private guardar(...)` compartido con un overload nuevo `subir(byte[] contenido, String nombreArchivo, String tipoMime, ...)`, y `MuestreoService.subirPoblacion` pasa los mismos bytes que ya leyó para parsear el Excel en vez de dejar que `EvidenciaService` vuelva a leer el `MultipartFile`. Se cerró la pregunta 5 de `HANDOFF.md` §14 con una nota `[CERRADO]` explicando por qué ya no aplica.

122/122 tests pasando (mismo número — es un refactor interno, sin comportamiento nuevo que testear), verificado con `mvn clean test` desde cero. Verificación manual con `curl`/Python (`requests`, porque el curl de este entorno tiene un bug real con la sintaxis `-F "archivo=@ruta;type=..."` — falla con "Exit code 26" apenas aparece `;type=`, sin importar la ruta; hay que usar `requests` o mandar el archivo sin forzar el tipo MIME) contra la app real: se subió el Excel de población real (`poblacion_manual.xlsx`, ya usado en una verificación anterior) de punta a punta — vista previa cruda, importación con mapeo de columnas (5 registros, Bs. 15.000 total, igual que siempre), la evidencia quedó guardada con el nombre/tipo MIME/tamaño exactos, y la descarga devolvió el archivo íntegro (mismo tamaño en bytes).

`HANDOFF.md` actualizado (punto 5 de la sección 14, marcado `[CERRADO]`).

Pendiente inmediato tras esa sesión: sin commit — el fix del doble `getBytes()` y el cierre de la pregunta obsoleta quedan para que el usuario los suba. Quedan dos ítems de deuda técnica que sí necesitan una decisión antes de poder resolverse (fórmula del Progreso %, límites de miembros por proyecto) — no se tocaron, a la espera de que el usuario decida.

**Misma sesión, después del fix del doble `getBytes()`:** el usuario pidió resolver también los dos ítems que quedaban pendientes de decisión. Se planificó (`EnterPlanMode`/`ExitPlanMode`) e implementó ambos, con el usuario delegando la decisión:

- **Progreso %**: se cambió de `% de sub-fases APROBADO` a `% de sub-fases con estado != null` — el razonamiento salió del propio mockup original (`HANDOFF.md` §14.3), que mostraba 100% junto a "En revisión", algo imposible si el % midiera aprobación en vez de contenido cargado.
- **Balance mínimo de roles**: nuevo guard (`ProyectoService.validarBalanceMinimo`, excepción `BalanceMinimoRolException`, 409) que no deja quitar ni degradar al último revisor o al último operativo de un proyecto que ya llegó a tener ambos — sin esos dos roles, `preparar`/`aprobar` fases queda bloqueado para cualquiera que no sea SUPERADMIN. A propósito **no** se exige el balance en la creación del proyecto, para no chocar con el flujo de invitaciones recién construido (crear solo, invitar al equipo después). Tampoco se puso un máximo de miembros — no hay ninguna razón de dominio para uno.

Al escribir el guard de balance se encontró (y corrigió) que dos tests de Sprint 2 (`agregarMiembroDuplicadoConflicto_cambiarRol_quitarMiembro`, `noSePuedeQuitarAlUltimoMiembro`) asumían implícitamente que se podía sacar al único revisor o al único operativo de un proyecto de 2 miembros sin problema — ninguno de los dos test probaba eso a propósito, era una combinación de roles arbitraria en su setup. Se ajustaron los roles usados en esos dos tests para que sigan probando lo que probaban originalmente (mecánica de alta/baja/cambio de rol, y el guard de último miembro) sin cruzarse con la regla nueva — el comportamiento nuevo en sí quedó cubierto por dos tests dedicados nuevos.

124/124 tests pasando (2 nuevos: `progresoMideContenidoPreparadoNoAprobacion`, `noSePuedeRomperElBalanceMinimoDeRoles`), verificado con `mvn clean test` desde cero. Verificación manual con `curl` contra la app real: se preparó (sin aprobar) una fase padre completa y se confirmó 100% de progreso con estado "en revisión" real; se armó un proyecto con 1 revisor + 1 operativo y se confirmó 409 al intentar sacar al operativo o degradar al revisor, y 204 al sacar a un revisor cuando había un segundo.

`HANDOFF.md` actualizado (§14, puntos 3 y 9, marcados `[RESUELTO]` con la decisión y su justificación).

El usuario hizo el commit de todo este lote: `054eca4` ("Porcentaje de progreso" — el nombre quedó corto, en realidad trae también el fix del doble `getBytes()` y el cierre de la pregunta obsoleta de HANDOFF §14, ver `git show --stat` si hace falta el detalle completo).

**Misma sesión, después del commit:** el usuario preguntó puntualmente por el último ítem que quedaba en la lista de deuda técnica sin marcar — el desbloqueo secuencial eliminado (línea aparte, no la tabla). Se aclaró que no era deuda técnica de código (ya estaba bien implementado y documentado como desviación deliberada en `HANDOFF.md` §6 regla 5) — lo único que faltaba era el recordatorio de mencionarlo en el documento de tesis, a cargo del usuario. El usuario pidió marcarlo como completo igual, así quedó (ver el ítem correspondiente arriba en esta misma sección). Con esto, la lista de deuda técnica de este archivo queda **sin ningún ítem abierto**.

El usuario pidió después una guía completa de endpoints para pasarle al Claude del frontend, basada en las 22 pantallas del canvas de mockups, lo más detallada posible. Se armó `GUIA_ENDPOINTS_FRONTEND.md` (raíz del repo) releyendo controllers/DTOs/validaciones reales de cada módulo (incluidos varios que no se habían vuelto a mirar en detalle esta sesión: `TokenResponse`, `ProyectoResponse`, `FaseResponse`, `HallazgoRequest/Response`, `EvaluacionRequest/Response`, `PoblacionPaginadaResponse`, la whitelist de MIME separada del diccionario) para no inventar ningún shape. Quedó organizada en las mismas 6 secciones que el canvas (Autenticación; Dashboard y proyecto; Fase 1-2; Fase 3; Fase 4; Fase 5 y administración), con una tabla por pantalla (elemento de la UI → endpoint → notas) y una tabla de referencia rápida al final con los ~50 endpoints. El encabezado Preparado/Revisado/Aprobado, que se repite en casi todas las pantallas de fase, se documentó una sola vez en la sección de convenciones generales en vez de repetirlo en cada pantalla.

Después, el usuario pidió un `README.md` real para el repo (no existía, solo el `HELP.md` genérico de Spring Initializr, que se dejó intacto). Se armó con las secciones típicas: stack, prerrequisitos, cómo levantar en local, usuario de arranque, variables de entorno, tests, build de la imagen Docker, estructura de carpetas, tabla de enlaces a la demás documentación del proyecto, y un resumen honesto del estado (qué falta y por qué).

El usuario preguntó específicamente si los comandos documentados en "Cómo levantar la app en local" y "Tests" del README funcionan **tal cual están escritos** — se corrieron exactamente esos comandos, sin variantes: `docker compose up -d`, `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` (con `curl http://localhost:8080/actuator/health` confirmando `UP`, y de yapa un login real con las credenciales de arranque documentadas, 200), y `./mvnw clean test` (124/124, `BUILD SUCCESS`). Los tres funcionaron sin ajustes.

Pendiente inmediato: sin commit — `README.md` y `GUIA_ENDPOINTS_FRONTEND.md`, quedan para que el usuario los suba. No queda ningún ítem de deuda técnica abierto en todo este archivo. Retomar cuando el frontend avance y encuentre algo que ajustar acá, o cuando llegue la cuenta de GCP para el sprint grande final (Cloud + IA).

**Sesión nueva (4 de septiembre):** el usuario, ya en desarrollo del frontend, pidió levantar el backend (Postgres + app) para que el Claude del frontend pudiera arrancar contra shapes reales de `/v3/api-docs` — confirmado `UP` y Swagger/OpenAPI respondiendo 200. Después preguntó qué tipos de pruebas tiene hoy el sistema (le pedirán unitarias, integración, regresión y usabilidad para la tesis) — se revisó el código real de test (no memoria): los 125 tests existentes son todos de integración (`@SpringBootTest`+`MockMvc`+Testcontainers, ninguno con Mockito puro sobre una clase aislada), regresión ya está cubierta de facto por `ci.yaml` corriendo la suite en cada push, y usabilidad no aplica al backend. Se anotó como deuda técnica pendiente (ver arriba) a pedido explícito del usuario, sin implementar nada todavía.

Más tarde, en una sesión aparte, el backend se había caído (Postgres y la app, sin proceso Java corriendo) — se relevantó normal con `docker compose up -d` + `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`.

**Misma sesión, pedido del frontend:** el Claude del repo `sad-ucb-frontend` pidió un filtro opcional `faseId` en `GET /proyectos/{id}/evidencias` — con `contexto=OTRO` (bloque "Documentos de respaldo") presente en las 11 sub-fases, el listado por proyecto sin este filtro devuelve todos los `OTRO` mezclados y el frontend recortaba en memoria (`soloDeLaFase` en `src/api/evidencias.ts`). El pedido llegó con el diseño ya completamente especificado (los tres archivos a tocar, con el patrón `:param IS NULL OR ...` ya usado para `contexto`/`cicloId`, y el criterio de no validar que la fase pertenezca al proyecto — un `faseId` ajeno da lista vacía, no 400, porque el control de acceso real ya es el `@PreAuthorize esMiembro` del proyecto del path), así que se implementó directo sin pasar por `EnterPlanMode`.

Se agregó `faseId` como tercer parámetro opcional en `EvidenciaRepository.buscar` (mismo patrón `AND (:faseId IS NULL OR e.faseId = :faseId)`), `EvidenciaService.listarPorProyecto` y `EvidenciaController.listarPorProyecto`. Se encontró en el camino un llamador directo del repositorio con la firma vieja de 3 argumentos que el pedido no mencionaba (`MpaBorradorService`, tres usos internos para contar cuestionarios/flujogramas/mapas de calor del anexo del MPA) — se actualizaron los tres a la firma nueva con `faseId=null` explícito, sin cambiar su comportamiento.

126/126 tests pasando (2 nuevos en `EvidenciaControllerTest`: `filtraEvidenciasPorFaseId` cubre sin-filtro/con-faseId/faseId+contexto=OTRO en un solo escenario con 3 evidencias en 2 sub-fases distintas, y `faseIdDeOtroProyectoDevuelveListaVacia` confirma el caso de borde explícitamente pedido), verificado con `mvn clean test` desde cero. Verificación manual con Python `requests` (no `curl -F`, mismo bug de siempre con `;type=` en este entorno) contra la app real, reiniciada para tomar el código nuevo: proyecto de prueba con evidencia en 3.1 (`CUESTIONARIO_CI`) + 3.1 (`OTRO`) + 3.2 (`FLUJOGRAMA`) — sin `faseId` trae las 3 (compatibilidad hacia atrás intacta), con `faseId=3.1` trae 2 (sin el flujograma de 3.2), con `faseId=3.1&contexto=OTRO` trae exactamente 1 (el caso real que motiva el cambio), y con un `faseId` de otro proyecto trae 0 sin error.

`GUIA_ENDPOINTS_FRONTEND.md` (fila de la Figura 25 y la tabla de referencia rápida de la §9) y `HANDOFF.md` §10 (tabla de Evidencias + nota `[ACTUALIZACIÓN — 2026-09-04]`) actualizados con el filtro nuevo.

Pendiente inmediato: sin commit — el cambio de `faseId` queda para que el usuario lo suba, junto con `README.md`/`GUIA_ENDPOINTS_FRONTEND.md` que ya venían sin commitear de la sesión anterior. Falta avisarle al Claude del frontend que ya puede sacar el recorte en memoria.

**Misma sesión, tras el commit `0f400c9` del filtro `faseId`:** segundo pedido del Claude de frontend, también con el diseño ya especificado: replicar en el backend la regla de contraseña que hoy solo vive en `sad-ucb-frontend/src/schemas/auth.ts` (letra + número, además del largo) — sin eso, cualquiera que llame la API directo (curl, Postman) puede registrarse con `12345678`. El pedido fue explícito en dos restricciones: no agregar mayúsculas/símbolos obligatorios (cita NIST 800-63B — pidió avisar antes de cambiar ese criterio) y no tocar `LoginRequest` (cuentas creadas antes de esta regla no deben quedar bloqueadas).

Se creó `@PasswordSegura` (`modules/seguridad/validation/PasswordSegura.java` + `PasswordSeguraValidator.java`, primera anotación de validación propia del proyecto) en vez de repetir un `@Pattern` con lookaheads en los dos DTOs — el pedido ya venía con esa preferencia, justificada por el tercer uso futuro (cambio de contraseña). Aplicada en `RegisterRequest.password` y `UsuarioCreateRequest.password` (los dos únicos puntos donde se fija una contraseña nueva), reemplazando el `@Size(min=8, max=100)` que tenían — la anotación nueva ya cubre el largo, no hace falta repetirlo. `null` se considera válido a propósito en el validador (la obligatoriedad la sigue cubriendo `@NotBlank`, para no reportar dos errores sobre el mismo campo cuando llega vacío).

Al escribir el test del borde superior exacto (pedido explícitamente: "exactamente 8 y exactamente 100 caracteres → 201"), apareció un bug real preexistente, no introducido por este cambio: `BCryptPasswordEncoder` de Spring Security rechaza con `IllegalArgumentException` ("password cannot be more than 72 bytes") cualquier contraseña de más de 72 bytes — el `@Size(max=100)` original ya tenía este problema, solo que ningún test anterior había ejercitado el límite superior real con una contraseña larga de verdad, así que nunca se había disparado. Se le avisó al usuario con `AskUserQuestion` antes de decidir nada (mismo criterio que pidió para el cambio de reglas de composición) — eligió bajar el máximo a 72 en vez de pre-hashear con SHA-256 antes de bcrypt o dejarlo para después. `LARGO_MAX` en `PasswordSeguraValidator` quedó en 72 con un comentario explicando por qué no es 100, y el mensaje de `@PasswordSegura` y toda la documentación tocada dicen "72", no "100".

135/135 tests pasando (10 nuevos: 5 en `AuthControllerTest` — solo letras, solo números, 7 caracteres, borde 8/72 exactos, y la regresión de que el login de una cuenta con contraseña vieja no compliant sigue funcionando —, y 5 equivalentes en `UsuarioControllerTest` para `POST /usuarios`), verificado con `mvn clean test` desde cero. Se revisaron todos los fixtures de test existentes antes de tocar nada: la constante `PASSWORD = "clave12345"` usada en las 21 clases de test ya cumplía la regla nueva (11 caracteres, letra+número), así que no hizo falta tocar ningún test de otro módulo.

Verificación manual con los `curl` exactos del pedido, contra la app real reiniciada con el código nuevo: `12345678` → 400 con `detail` `"password: La contraseña debe tener entre 8 y 72 caracteres e incluir al menos una letra y un número."` (asociado al campo, formato `campo: mensaje` de siempre); `abcdefgh` → 400 igual; `abc12345` → 201; login del admin sembrado (`admin123`, que ya cumplía la regla desde antes) → 200 con `accessToken`.

`HANDOFF.md` (nota `[ACTUALIZACIÓN — 2026-09-04]` en la sección de Gestión de usuarios, con el detalle del hallazgo de bcrypt incluido), `GUIA_ENDPOINTS_FRONTEND.md` (Figura 14 y la fila de `POST /usuarios`) actualizados.

Pendiente inmediato: sin commit — el módulo `validation` nuevo, los dos DTOs, los tests y la documentación quedan para que el usuario los suba. Falta avisarle al Claude del frontend que la regla ya es real en el backend (puede simplificar su propio manejo de errores si estaba duplicando la validación como una segunda capa defensiva, aunque no hace falta que saque la del schema de Zod/Yup del lado del cliente — sigue siendo útil para feedback inmediato sin round-trip).

**Misma sesión, tras la contraseña ya commiteada por el usuario:** tercer pedido del Claude de frontend, otra vez con el diseño ya especificado (código de ejemplo del `@Query` incluido, siguiendo el idioma de `EvidenciaRepository.buscar` del filtro de `faseId`): agregar `q` (búsqueda libre por nombre/email) y `activo` (Boolean) a `GET /usuarios`, con ~40 cuentas ya incómodas de recorrer a mano y sin buscador.

El pedido incluía una decisión explícita a tomar: acentos. Se eligió **no** resolverlos (opción a) sobre habilitar `unaccent` de Postgres (opción b) — con ~40 filas no hay problema de rendimiento que justifique una migración + índice funcional nuevos, y es un cambio aditivo fácil de agregar después si hiciera falta. Quedó anotado explícitamente en `NEXT_STEPS.md` y `HANDOFF.md`, como pidió el usuario, para que no se lea como un bug no documentado más adelante.

Implementación: `UsuarioRepository.buscar` (`@Query` paginado con los dos filtros vía `:param IS NULL OR ...`, mismo patrón que `EvidenciaRepository`), `UsuarioService.listar` (normaliza `q`: `trim()`, vacío/blanco → `null`, para que borrar el buscador muestre la lista completa en vez de cero resultados), `UsuarioController` documentado en el `@Operation`.

Al escribir los tests apareció un segundo bug real preexistente en esta sesión (después del límite de bcrypt con la contraseña): la query original tal como venía sugerida en el pedido (`LOWER(u.nombre) LIKE LOWER(CONCAT('%', :q, '%'))`) hace explotar Postgres con `function lower(bytea) does not exist` en cuanto `:q` es `null` — Hibernate no logra inferir el tipo del parámetro nulo dentro de la función, y Postgres termina resolviendo el `CONCAT`/`LOWER` como si el argumento fuera binario. Es un problema conocido de Hibernate+PGJDBC con parámetros nulos envueltos en funciones, no algo específico de este proyecto. Se resolvió armando el patrón `%texto%` (ya en minúsculas) del lado de Java antes de bindearlo, así `LOWER` en SQL solo envuelve columnas reales (`u.nombre`/`u.email`), nunca el parámetro — evita la ambigüedad de tipos de raíz. Quedó comentado en el repositorio para que no se repita el mismo error si aparece otro filtro de texto opcional más adelante.

142/142 tests pasando (7 nuevos en `UsuarioControllerTest`: match por nombre, match por email, case-insensitive, `q` en blanco no filtra, `activo=false` trae solo inactivos, `q`+`activo` combinan con AND, y el importante — `totalElements`/`totalPages` reflejan el total filtrado con `size=1` forzando varias páginas, no el tamaño de la página ni el total de toda la tabla), verificado con `mvn clean test` desde cero. Como la base de Testcontainers se comparte entre clases de test en una misma corrida (contexto de Spring cacheado, confirmado por convención ya usada en otros módulos), cada test nuevo usa un marcador único (`UUID`) en nombre o email para no matchear usuarios creados por otros tests de la suite.

Verificación manual con Python `requests` contra la app real, reiniciada con el código nuevo: usuario con nombre marcado (`PEREZ-<marca>`, activo) y otro (inactivo) creados vía `POST /usuarios`; `q` en minúsculas encontró el nombre en mayúsculas, `q` con el fragmento de email lo encontró también, `activo=false` trajo solo el inactivo, `q`+`activo=true` combinado trajo solo el activo, y tanto sin filtros como con `q` en blanco el `page.totalElements` dio igual (44, el total real de usuarios en la base de desarrollo local) — confirmando que nada rompió el comportamiento de siempre.

`HANDOFF.md` (nota `[ACTUALIZACIÓN — 2026-09-04 (2)]`) y `GUIA_ENDPOINTS_FRONTEND.md` (Figura 27 y la tabla de referencia rápida de la §9) actualizados con los dos filtros nuevos y la forma de la respuesta paginada (`{content, page: {size, number, totalElements, totalPages}}`, `PagedModel` de Spring Data — primera vez que se documenta esa forma en la guía, aunque ya se usaba desde Sprint 1).

Pendiente inmediato: sin commit — el cambio de búsqueda/filtro (`UsuarioRepository`/`UsuarioService`/`UsuarioController`, tests, documentación) queda para que el usuario lo suba. Falta avisarle al Claude del frontend que ya puede conectar el buscador y el toggle "Mostrar inactivos" de la Figura 27 contra los endpoints reales.

**Misma sesión, cuarto pedido del Claude de frontend:** mismo problema que `GET /usuarios`, esta vez sobre `GET /proyectos` (29 proyectos ya son 3 páginas, y una cuenta SUPERADMIN los ve todos). El pedido explícitamente reutilizaba el diseño recién resuelto (`q`, mismo nombre y semántica que en usuarios, para no tener dos convenciones de búsqueda) y agregaba un ángulo nuevo, marcado como crítico de seguridad: `ProyectoService.listar` se bifurca por rol (`findAll` para SUPERADMIN, `findByMiembroUsuarioId` para el resto) — el pedido advertía explícitamente contra dos formas de romperlo: implementar el filtro en una sola rama (dejando el `q` de un usuario normal ignorado en silencio) o colapsar las dos ramas en una query con el scoping de membresía condicionado a un parámetro que pudiera llegar `null` (ahí es donde un usuario normal terminaría viendo proyectos ajenos — "en una herramienta donde se califica el trabajo de los estudiantes, eso es una fuga de datos, no un bug cosmético", tal como lo planteó el usuario).

Se mantuvieron **dos consultas separadas** en `ProyectoRepository` (`buscar`, sobre todos los proyectos; `buscarPorMiembro`, con el `WHERE p.id IN (...)` de membresía ya existente más los mismos dos filtros) en vez de una sola query condicional — cada rama de `ProyectoService.listar` llama a la consulta que le corresponde, sin ningún parámetro que decida si el scoping de membresía aplica o no. El método `findByMiembroUsuarioId` que existía antes (usado solo ahí) se sacó, reemplazado por `buscarPorMiembro`; `findRecientesPorMiembro`/`contarPorEstadoDeMiembro` (usados por el dashboard) quedaron intactos, no los toca este cambio.

Mismo cuidado técnico que en `UsuarioRepository.buscar` de la tarea anterior (ya resuelto, reutilizado tal cual): el patrón `%texto%` se arma en `ProyectoService.listar` con Java (`trim()`, vacío/blanco → `null`, luego `"%" + q.toLowerCase() + "%"`) antes de pasarlo al `@Query`, no con `CONCAT()`/`LOWER()` sobre el parámetro en JPQL — evita el mismo `function lower(bytea) does not exist` de Postgres que ya había aparecido con usuarios. Mismo criterio sobre acentos, sin resolverlos, por consistencia entre las dos búsquedas del sistema (el pedido fue explícito: que las dos se comporten igual es más importante que cuál de las dos opciones se elige).

151/151 tests pasando (9 nuevos en `ProyectoControllerTest`: match por nombre, por razonSocial, case-insensitive, `q` en blanco no filtra, `estado` filtra, `q`+`estado` combinan, `totalElements` refleja el total filtrado, y los dos de seguridad — un usuario no-superadmin buscando con `q` no ve un proyecto ajeno aunque su nombre matchee el marcador, y SUPERADMIN sí lo ve buscando lo mismo), verificado con `mvn clean test` desde cero. Para los tests de `estado` se agregó `ProyectoRepository` como dependencia del test (no había hasta ahora) para poder mover un proyecto a un estado distinto de `POR_INICIAR` directo por repositorio — no hay ningún endpoint que cambie `estado` a mano, se recalcula solo tras las transiciones de fase.

Verificación manual con Python `requests` contra la app real, reiniciada con el código nuevo — el caso crítico primero: dos usuarios sin relación, cada uno con un proyecto propio con el mismo marcador en el nombre; el usuario A buscando por ese marcador solo ve su propio proyecto (confirmado con un `assert` explícito de que el proyecto de B no aparece), mientras que SUPERADMIN buscando lo mismo ve los dos. También confirmados `estado` filtrando y `q` en blanco dando el mismo total (31) que sin filtro.

`HANDOFF.md` (nota `[ACTUALIZACIÓN — 2026-09-04 (3)]` en la sección de Proyectos, con el razonamiento de seguridad completo) y `GUIA_ENDPOINTS_FRONTEND.md` (Figura 19 y la tabla de referencia rápida de la §9) actualizados.

Pendiente inmediato: sin commit — el cambio de búsqueda/filtro de proyectos (`ProyectoRepository`/`ProyectoService`/`ProyectoController`, tests, documentación) queda para que el usuario lo suba, junto con el de usuarios que sigue pendiente de la tarea anterior. Falta avisarle al Claude del frontend que ya puede conectar el buscador y el filtro de estado de la Figura 19.

**Misma sesión, quinto pedido del Claude de frontend:** concepto de dominio nuevo, no una extensión más del filtro de texto — período académico. Motivo: cada semestre entra una cohorte de estudiantes nueva y crea sus propios proyectos; la lista acumulada para SUPERADMIN crece indefinidamente, y aunque `q` ayuda a encontrar algo puntual, no responde "mostrame lo de este semestre". El pedido descartó explícitamente la opción de borrar lo viejo: son trabajos calificados, y `fase_historial` es la evidencia de lo que hizo cada alumno — el período es para filtrar el acumulado, no para purgarlo.

**Decisión de formato, tomada por el usuario y documentada acá para que no se relea como capricho:** `AAAA-N` fijo (`N` ∈ {1,2}, ej. `"2026-1"`), no texto libre. La razón no es estética — es que todo el valor de la columna es agrupar, y con texto libre conviven `"2026-1"`, `"2026-I"`, `"1/2026"` y `"Semestre 1"` como si fueran cohortes distintas, dejando el filtro inservible. De regalo, ese formato ordena bien alfabéticamente (`"2026-1" < "2026-2" < "2027-1"`), así que `GET /proyectos/periodos` no necesita ninguna lógica de ordenamiento especial, solo `ORDER BY p.periodo DESC` sobre el string. Validado en dos capas a propósito: `CHECK (periodo IS NULL OR periodo ~ '^\d{4}-[12]$')` en la migración `V10__proyecto_periodo.sql` (defensa real, cubre cualquier vía de escritura futura) y `@Pattern` en `ProyectoCreateRequest`/`ProyectoUpdateRequest` (mensaje de error legible antes de llegar a la base).

**Nullable vs. obligatorio, con una asimetría deliberada entre crear y editar:** la columna admite `NULL` porque los proyectos anteriores a este concepto no pertenecen a ninguna cohorte real — inventarles una sería peor que dejarlos sin dato. `ProyectoCreateRequest.periodo` es `@NotBlank @Pattern` (obligatorio, de acá en adelante todo proyecto nuevo lo tiene), pero `ProyectoUpdateRequest.periodo` quedó **opcional** (`@Pattern` sin `@NotBlank`) — si fuera obligatorio ahí, un proyecto legado con `periodo=null` no podría editar ni su nombre sin que alguien le invente una cohorte primero, exactamente lo que la nulabilidad de la columna busca evitar. Explícitamente **no se deriva de `fechaInicio`**: un proyecto puede arrancar en enero y cruzar el corte del semestre académico (que no coincide con la mitad exacta del calendario), y un valor calculado no se puede corregir a mano cuando queda mal — por eso es un campo propio, explícito y editable.

Implementación: migración `V10__proyecto_periodo.sql` (columna + `CHECK`, aditiva, no toca `V1__baseline.sql`); `Proyecto.periodo` nuevo; `ProyectoCreateRequest`/`ProyectoUpdateRequest`/`ProyectoResponse`/`ProyectoListItemResponse` con el campo (asimetría `@NotBlank` vs. opcional ya explicada); `ProyectoService.crear`/`actualizar` lo asignan. El filtro se sumó como tercer parámetro a las mismas dos consultas separadas de la tarea anterior (`ProyectoRepository.buscar`/`buscarPorMiembro`), con el mismo patrón `AND (:periodo IS NULL OR p.periodo = :periodo)` — comparación **exacta**, no parcial como `q` (agrupar por cohorte exige matchear `"2026-1"` completo). `GET /proyectos/periodos` (`ProyectoController.listarPeriodos`) reutiliza el mismo criterio de autoscoping por rol del listado, con dos consultas propias (`listarPeriodosDistintos`/`listarPeriodosDistintosPorMiembro`) — mismo argumento de seguridad de la tarea anterior: nunca una sola consulta con el scoping condicionado a un parámetro nulo, aunque acá el valor en sí no sea sensible (es "para no tener dos criterios de visibilidad conviviendo sobre el mismo recurso", como lo planteó el usuario).

158/158 tests pasando (13 nuevos en `ProyectoControllerTest`): el `CHECK` de la base rechazando un formato inválido escrito directo por repositorio (`assertThatThrownBy` sobre `DataIntegrityViolationException`, sin pasar por el DTO — para probar la defensa real, no solo la de la API), crear sin `periodo` → 400, crear con formato inválido (`"Semestre 1"`) → 400, crear con `"2026-1"` → 201 con el valor reflejado en la respuesta, el filtro trayendo solo la cohorte pedida, `q`+`estado`+`periodo` combinando los tres a la vez (con dos proyectos "casi coincidentes" que fallan por un solo campo distinto cada uno, para probar que el AND es real), `totalElements` reflejando el total filtrado con `size=1` forzando varias páginas, el caso de seguridad de siempre (usuario no-superadmin filtrando por `periodo` no ve un proyecto ajeno de la misma cohorte), y `/periodos` ordenado descendente con un cuarto proyecto aparte cuyo `periodo` se anula directo por repositorio para confirmar que no aparece. Se encontró y corrigió un bug en el propio test durante la escritura: la primera versión anulaba el período del mismo proyecto que después esperaba encontrar en la lista (contradicción trivial, atrapada por el test fallando como corresponde) — se separó en un cuarto proyecto dedicado solo al caso `NULL`. Verificado con `mvn clean test` desde cero.

Como `ProyectoCreateRequest` ahora exige `periodo`, los **19 usos existentes** de `POST /proyectos` en los fixtures de otras 14 clases de test (evidencia, fase, muestreo, riesgo, materialidad, mpa, hallazgo, evaluación, invitación, ciclo, alcance, conocimiento, dashboard, además de los de esta misma clase) habrían empezado a fallar con 400 — se les agregó `"periodo":"2026-1"` a cada body vía una única sustitución de texto sobre el patrón literal `"moneda":"BOB","rolCreador"` (verificado antes de aplicarla que el patrón no aparecía en ningún lugar que no fuera un body de creación real, para no tocar por error los bodies de `PUT`, que no lo necesitan al ser opcional ahí).

Verificación manual con Python `requests` contra la app real, reiniciada con la migración `V10` aplicada: crear sin `periodo` → 400 (mensaje "no debe estar vacío"), con formato inválido (`"2026-I"`) → 400 (mensaje legible del `@Pattern`), con `"2026-1"` → 201 reflejando el valor; filtro por `periodo` trayendo solo esa cohorte; `GET /proyectos/periodos` devolviendo la lista real de la base de desarrollo, sin nulos y en orden descendente confirmado contra `sorted(..., reverse=True)`.

`HANDOFF.md` ganó una explicación del concepto como dominio nuevo (no solo una nota de endpoint) en la sección de Proyectos, con las cuatro decisiones de diseño explícitas (no derivarlo de fecha, no borrar lo viejo, formato fijo, nullable-en-base-obligatorio-al-crear) — más el detalle técnico de implementación aparte, siguiendo el mismo patrón que las notas anteriores. `GUIA_ENDPOINTS_FRONTEND.md` actualizado: Figura 16 (campo período en el formulario de creación, marcado obligatorio con la advertencia de no derivarlo de la fecha), Figura 19 (filtro de período + cómo poblar el desplegable desde `/periodos`) y la tabla de referencia rápida de la §9.

Pendiente inmediato tras esa sesión: el usuario terminó commiteando los tres lotes por separado (`2377970` "Busqueda de usuarios superadmin", `37e12c2` "Buscar proyectos", `69c5cdd` "Periodos de creacion de proyectos") — confirmado con `git log` al arrancar la sesión siguiente. Falta avisarle al Claude del frontend que ya puede agregar el campo/filtro de período a las Figuras 16 y 19.

---

**Sesión nueva (7 de septiembre):** el usuario trajo **cinco correcciones** reportadas desde el frontend, cada una con evidencia verificada contra el backend corriendo (no solo leyendo código), ordenadas por importancia y sin dependencias entre sí. Las cinco se implementaron, testearon y verificaron manualmente en la misma sesión.

**1. Un SUPERADMIN podía dejar el sistema sin administrador (la más urgente — el sistema opera con un único SUPERADMIN, así que era el único punto de fallo real).** Tres agujeros que llevan al mismo lugar, tapados juntos porque tapar solo uno no servía: `UsuarioService.eliminar` (desactivarse a uno mismo), `actualizar` con `activo:false` sobre la propia cuenta, y `actualizar` con `rolSistema:USUARIO` sobre la propia cuenta. Nueva `AutoBloqueoSuperadminException` (409, título "Auto-bloqueo", mismo patrón que `UltimoMiembroException`/`BalanceMinimoRolException`). `UsuarioController` pasa el id del solicitante desde `@AuthenticationPrincipal` a los dos métodos del servicio — mismo mecanismo que ya usaba `EvidenciaController`, en vez de leer el `SecurityContext` dentro del servicio, tal como pidió el usuario. Se agregó también, tal como sugirió el propio pedido, un guard extra de "queda al menos un SUPERADMIN activo" al final de ambos métodos — marcado explícitamente en el código como **defensa en profundidad, no la regla que sostiene la invariante** (los tres chequeos de arriba ya la garantizan matemáticamente), para que nadie lo lea como redundante y lo borre. `UsuarioRepository.existsByRolSistemaAndActivoTrue` nueva (a diferencia de `existsByRolSistema`, sí mira `activo`) — la usa tanto este guard como el bootstrap de rescate (punto 5).

**2. `DELETE /proyectos/{id}` fallaba con 500 en cualquier proyecto con actividad.** Causa confirmada: `notificacion.proyecto_id`/`fase_id`, `auditoria_log.proyecto_id` y `rag_consulta_log.proyecto_id` no tenían `ON DELETE` en el baseline — bastaba con preparar una sola fase (genera notificación) para volver el proyecto imborrable. Migración `V11__proyecto_delete_fk.sql`, con el criterio distinto por tabla que pidió el usuario (no cascade parejo): `notificacion` → `ON DELETE CASCADE` (una notificación de un proyecto que ya no existe no sirve); `auditoria_log`/`rag_consulta_log` → `ON DELETE SET NULL` (trazabilidad, tienen que sobrevivir al borrado que auditan). Se preguntó explícitamente por la decisión de negocio ("¿debería poder borrarse un proyecto con fases aprobadas?") y el usuario dejó la sugerencia propia como default a implementar: rechazar con 409 (`ProyectoConFasesAprobadasException` nueva, `FaseRepository.existsByProyectoIdAndEstado`) — es trabajo terminado y calificado, el borrado queda para proyectos de error/prueba. `ProyectoService.eliminar` ganó `@Auditable(accion = "PROYECTO_ELIMINADO")`, que no tenía — el registro de auditoría queda con `proyecto_id = NULL` desde el insert (el proyecto ya no existe para cuando el aspecto `@AfterReturning` corre — no hay id al que apuntar, así que no es el `ON DELETE SET NULL` de la migración el que actúa acá, es simplemente que nunca se intenta insertar una referencia a un id inexistente), pero el id borrado queda preservado en el `detalle` JSON del log.

**3. La política de contraseña contaba caracteres donde bcrypt cuenta bytes.** `PasswordSeguraValidator` usaba `password.length()` (UTF-16); el límite de 72 es de bcrypt, que mide bytes UTF-8. 71 "á" + 1 dígito son 72 caracteres pero 143 bytes — pasaba el validador y reventaba después en el encoder con un 500 (`IllegalArgumentException`), exactamente el caso que la anotación decía evitar en su propio comentario. Corregido comparando `password.getBytes(StandardCharsets.UTF_8).length` contra el máximo (el mínimo de 8 sigue en caracteres). Se corrigió de paso el Javadoc de `PasswordSegura`, que todavía decía "8 a 100 caracteres" cuando el validador y el `message()` usan 72 — quedó desalineado desde la sesión donde se bajó el máximo de 100 a 72 por el límite de bcrypt.

**4. No se podía filtrar los proyectos sin período.** El filtro `periodo` de `GET /proyectos` comparaba exacto contra un valor, sin forma de pedir `IS NULL` (los proyectos creados antes de que existiera el campo). Se agregó el valor centinela reservado `periodo=SIN_PERIODO` (constante `ProyectoService.SIN_PERIODO`), resuelto en el service a un segundo parámetro booleano (`sinPeriodo`) para no complicar la comparación normal de `periodo` con lógica de centinela mezclada — las dos consultas (`buscar`/`buscarPorMiembro`) quedaron con `(sinPeriodo=true AND periodo IS NULL) OR (sinPeriodo=false AND filtro normal)`, con paréntesis explícitos aunque la precedencia de JPQL ya lo resolviera sola. Combina con `q` y `estado` igual que antes, mismo cuidado de no tocar el scoping por membresía.

**5. En producción no había forma de crear ni recuperar el primer SUPERADMIN.** `AdminBootstrapRunner` era `@Profile("dev")` con las credenciales de conveniencia hardcodeadas solo en `application-dev.yaml` — convertido en mecanismo de rescate ("break-glass"), tal como pidió el usuario:
- Sin `@Profile`: corre en cualquier entorno, actúa solo si hay configuración presente. Las propiedades se movieron a `application.yaml` (base) **sin default** para `email`/`password` (`${BOOTSTRAP_ADMIN_EMAIL:}`, vacío) — los defaults de conveniencia (`admin@ucb.edu.bo`/`admin123`) siguen únicamente en `application-dev.yaml`, no pueden aplicarse fuera de dev.
- El disparo pasó de "existe algún SUPERADMIN" a "existe algún SUPERADMIN **activo**" (misma `existsByRolSistemaAndActivoTrue` del punto 1) — con eso se convierte en rescate: si ya hay uno operable, no toca nada aunque la config esté presente (no es un reset de contraseña en cada arranque).
- Nunca inserta a ciegas: busca por email primero (`usuario.email` es `UNIQUE`) y **reactiva** (fuerza `activo=true`, `rolSistema=SUPERADMIN`, re-hashea la contraseña configurada) si la cuenta ya existe desactivada o degradada, en vez de arriesgar una violación de constraint intentando crear una fila nueva con el mismo email.
- Falla rápido y ruidoso: sin SUPERADMIN activo y sin configuración, `run()` tira `IllegalStateException` con el nombre de las variables que faltan — aborta el arranque completo de Spring Boot a propósito.
- `log.warn` (no `log.info`, como era antes para el caso "creado") en cada creación o reactivación, con el email — tiene que verse en los logs de Cloud Run.

**Procedimiento operativo de rescate, en tres pasos (documentado acá porque el pedido fue explícito en pedirlo):**
1. **Setear** las variables de entorno `BOOTSTRAP_ADMIN_EMAIL` y `BOOTSTRAP_ADMIN_PASSWORD` en el entorno de despliegue (Cloud Run: variables de entorno del servicio) con el email real del SUPERADMIN a rescatar/crear y una contraseña que cumpla `@PasswordSegura` (8-72 bytes UTF-8, letra + número).
2. **Reiniciar** la aplicación (un nuevo despliegue o un restart del servicio alcanza — el rescate corre en `CommandLineRunner.run()`, al arrancar). Si la cuenta con ese email ya existía (desactivada o degradada), queda reactivada con `rolSistema=SUPERADMIN` y esa contraseña; si no existía, se crea. Confirmar en los logs la línea `WARN` con el email.
3. **Volver a quitar** las variables de entorno (o al menos `BOOTSTRAP_ADMIN_PASSWORD`) una vez confirmado el acceso, y reiniciar de nuevo — dejarlas puestas no rompe nada (el runner no hace nada mientras haya un SUPERADMIN activo), pero no hay necesidad de mantener una contraseña de rescate en la configuración del servicio más tiempo del necesario. **La contraseña de bootstrap queda vigente hasta que alguien la cambie manualmente** (no hay expiración automática ni de un solo uso) — cambiarla desde `PUT /usuarios/{id}` o el flujo que exista una vez adentro es responsabilidad de quien hizo el rescate.

**Cuidado transversal, no atado a un fix puntual:** varios de estos bugs (2 y 3) terminaban en un 500 con la excepción real filtrada al cliente (`DataIntegrityViolationException`, `IllegalArgumentException`), porque `GlobalExceptionHandler` no tenía un manejador genérico. Se agregó `@ExceptionHandler(Exception.class)` al final de la clase (el menos específico — Spring solo lo usa cuando nada más aplica): loguea la excepción completa server-side y devuelve un `ProblemDetail` 500 genérico sin mensaje ni traza real. No depende de que las causas puntuales ya estén arregladas — es la red para el próximo bug no controlado.

**Testing — la única complicación no trivial de la sesión.** `AdminBootstrapRunner` ya no tiene `@Profile("dev")`, así que empezó a correr también al arrancar el contexto compartido de los ~160 tests de integración existentes (Spring Test cachea un solo contexto/contenedor Testcontainers para toda la corrida). Sin configuración de bootstrap y sin ningún SUPERADMIN en una base recién creada, el runner tiraba `IllegalStateException` y **toda la suite fallaba al arrancar el contexto** — comportamiento correcto en producción, catastrófico en tests. Primer intento: un `src/test/resources/application.yaml` con las dos propiedades — **error real**: Spring Boot no mezcla dos `application.yaml` con el mismo nombre en classpaths distintos (main/test), el del classpath de test **reemplaza por completo** al de main (no es el comportamiento de los archivos `application-{profile}.yaml`, que sí se mezclan) — la suite entera pasó a fallar por `Could not resolve placeholder 'sad-ucb.jwt.secret'` porque se perdió toda la config base (JWT, CORS, storage). Se resolvió sin tocar ningún `application.yaml`: `BOOTSTRAP_ADMIN_EMAIL`/`BOOTSTRAP_ADMIN_PASSWORD` como `systemPropertyVariables` del plugin `maven-surefire-plugin` en `pom.xml` — Spring resuelve `${VAR:default}` contra propiedades de sistema igual que contra variables de entorno, sin ningún archivo de config nuevo ni riesgo de sombra.

La lógica de decisión del runner en sí (`AdminBootstrapRunnerTest`, nuevo) se probó **unitario con Mockito puro**, sin `@SpringBootTest` — primera prueba unitaria real del proyecto (hasta ahora la deuda técnica de "pruebas unitarias" seguía abierta, ver ítem de arriba). No por preferencia de estilo: el caso "la aplicación no arranca sin config ni SUPERADMIN activo" tira una excepción desde `run()` que, en un `@SpringBootTest` real, abortaría el contexto compartido que usan todas las demás pruebas — probarlo unitario es la única forma de ejercitar ese camino sin tirar abajo el resto de la suite. 6 tests: no hace nada si ya hay SUPERADMIN activo (ni siquiera busca por email), reactiva una cuenta desactivada, promueve una cuenta que quedó como `USUARIO`, crea una nueva si no existe ninguna con ese email, no arranca (mensaje con las variables faltantes) sin config y sin admin activo, y no falla por falta de config si ya hay un admin activo.

175/175 tests pasando en total (17 nuevos: 4 en `UsuarioControllerTest` para el auto-bloqueo — los tres caminos bloqueados sobre la propia cuenta más uno confirmando que sigue funcionando sobre otro usuario —, 6 en `ProyectoControllerTest` para el borrado con FK arregladas — con notificaciones+evidencias, el registro de auditoría con `proyecto_id` nulo, el guard de fases aprobadas, y tres para `periodo=SIN_PERIODO` —, 1 en `AuthControllerTest` para la contraseña acentuada, y 6 en el `AdminBootstrapRunnerTest` nuevo), verificado con `mvn clean test` desde cero. En el camino se encontraron y corrigieron dos bugs en los propios tests: los dos tests de borrado de proyecto usaban el token del creador operativo (SENIOR) en vez del revisor (GERENTE) para el `DELETE`, que requiere `esRevisor` — daban 403 en vez de probar lo que debían; y la aserción del `detalle` JSON del log de auditoría comparaba contra el string armado a mano en el aspecto (`"id":85`, sin espacio) en vez de su forma canónica ya normalizada por Postgres al guardarla como `jsonb` (`"id": 85`, con espacio).

Verificación manual contra la app real, reiniciada con las migraciones `V10`+`V11` aplicadas (confirmado con `flyway_schema_history`): los 5 fixes probados con Python `requests` uno por uno — auto-bloqueo con una cuenta SUPERADMIN descartable (no la real) confirmando los 3 caminos bloqueados y el login siguiendo funcionando después; borrado de un proyecto con notificación+evidencia real (antes 500, ahora 204) y de uno con fase aprobada (409); registro con la contraseña acentuada de 143 bytes (400 controlado, no 500); filtro `SIN_PERIODO` trayendo exactamente los proyectos con `periodo IS NULL` de la base real (38 en ese momento) y excluyendo los que sí tienen período asignado. El mecanismo de rescate del punto 5 (reactivar una cuenta) **no se verificó en vivo** — hacerlo hubiera requerido desactivar temporalmente al SUPERADMIN real (`admin@ucb.edu.bo`) del entorno de desarrollo del usuario para forzar el camino de "sin SUPERADMIN activo", un riesgo innecesario dado que los 6 tests unitarios ya cubren esa lógica de forma precisa y sin tocar nada real; sí se confirmó que el arranque normal (SUPERADMIN activo + config de dev presente → no hace nada) funciona, porque la app entera arrancó bien con el código nuevo.

`HANDOFF.md` ganó: la nota del auto-bloqueo y el mecanismo de rescate como conceptos de dominio (no detalle de endpoint) en la sección de Gestión de usuarios; la nota del fix de `DELETE /proyectos` (FK + guard de fases aprobadas) en la sección de Proyectos, con una corrección al punto 7 de la §14 que ya no reflejaba la realidad; la corrección del byte-vs-carácter como addendum a la nota de contraseña existente; y una subsección nueva "Manejo de errores" en §13 sobre el catch-all de `GlobalExceptionHandler`. `GUIA_ENDPOINTS_FRONTEND.md` actualizado: Figura 27 (409 de auto-bloqueo en PUT/DELETE, con la sugerencia de esconder el botón "Desactivar" en la propia fila), la tabla de referencia rápida (DELETE proyectos con el guard de fases aprobadas), y Figura 19 (mención de `periodo=SIN_PERIODO` para la opción "Sin período asignado" del desplegable).

Pendiente inmediato: sin commit — los cinco fixes (siete archivos nuevos: 2 excepciones, 1 migración, el paquete de test `seguridad/config`; y una veintena modificados) quedan para que el usuario los suba. No queda ningún ítem de deuda técnica abierto en este archivo que no dependa de IA/GCP o de una decisión externa (Gemini, GCP) — salvo las pruebas unitarias del resto del backend, que siguen anotadas como pendientes y ahora tienen un primer precedente real (`AdminBootstrapRunnerTest`) para seguir si se retoma.

**Mismo día, después de entregar los cinco fixes:** dos pedidos cortos de seguimiento. Primero, el usuario pidió un resumen en texto plano de los cinco cambios para pasarle al lado del frontend (no un archivo, solo el mensaje del chat) — se armó como digest corto con los dos códigos de error nuevos en tabla. Después preguntó si en el repo del frontend (`sad-ucb-frontend`) existía un `GUIA_FRONTEND.md` propio que también hubiera que actualizar — sí existía, pero era una copia congelada del 3 de septiembre, sin ninguno de los cambios posteriores (ni siquiera los de sesiones anteriores a esta: filtro `faseId`, política de contraseña, búsqueda de usuarios/proyectos, período académico). Se reemplazó con el contenido completo y al día del `GUIA_ENDPOINTS_FRONTEND.md` de este repo, más una sección nueva (§10) con los dos `title` de error nuevos en tabla — confirmado con `git status` en ese repo que no se tocó ningún otro archivo (había trabajo en curso del lado del frontend sin relación).

Por último, el usuario notó (revisión propia, no reportada desde el frontend esta vez) que los tres mensajes de `AutoBloqueoSuperadminException` habían quedado en voseo ("podés", "vos mismo") mientras el resto de los mensajes de error de la API está en tuteo — inconsistencia real, no cosmética, porque el frontend muestra `detail` tal cual. Corregidos a tuteo, las dos cadenas idénticas extraídas a `UsuarioService.MENSAJE_AUTOBLOQUEO_DESACTIVAR`. Ningún test dependía del texto exacto (solo del `title`), así que no hizo falta tocar ninguno. 175/175 pasando, verificado con `mvn clean test` desde cero, y los tres mensajes confirmados en español neutro contra la app real reiniciada. Se anotó la convención en `HANDOFF.md` §15 (tuteo en mensajes de cara al usuario, voseo solo en comentarios/documentación) para que no se repita en un módulo futuro — no hay ningún test ni lint que lo atrape solo, hay que acordarse al escribir el mensaje.

Pendiente inmediato: sigue sin commit el lote completo de los cinco fixes más esta corrección de mensajes (todo junto, mismo estado de antes). El `GUIA_FRONTEND.md` del repo del frontend también quedó actualizado y sin commitear ahí — es responsabilidad de esa sesión/repo subirlo.

**Actualización posterior:** el usuario commiteó el lote completo (cinco fixes + corrección de voseo) en un solo commit, `3895b71` ("Eliminacion de proyectos") — confirmado con `git show --stat` y comparando el contenido de `UsuarioService.java` en ese commit contra lo esperado.

---

**Sesión del 7 de septiembre, segunda tanda — dos funciones independientes pedidas por el usuario, sin bloqueo externo.**

**1. `POST /auth/cambiar-password`.** Contrato dado con el pedido: autenticado, `id` del token (nunca por parámetro, no es endpoint de administración), body `{passwordActual, passwordNueva}` con `passwordNueva` validada por `@PasswordSegura`, 401 si la actual no coincide, 400 si la nueva es igual a la actual, 204 si sale bien. El pedido dejaba explícitamente a decisión propia qué hacer con las sesiones abiertas tras el cambio, con la sugerencia de invalidarlas.

Se decidió invalidar **todas** las sesiones (access y refresh, en cualquier dispositivo) — es justo el motivo por el que alguien cambia la contraseña con urgencia. Primer diseño: un campo `tokensValidosDesde` (`OffsetDateTime`) en `Usuario`, comparado contra el `iat` de cada token (migración `V12`). **Se rompió toda la suite de tests casi al primer intento** (149 de 183 fallando, todos con 401 en cascada) — la causa: el claim `"iat"` de un JWT es un `NumericDate` en **segundos** (RFC 7519, sin fracción), mientras que `tokensValidosDesde` se guardaba con precisión de microsegundos. Un usuario creado y logueado en el mismo segundo de reloj (el caso normal en un test, y no imposible en producción) generaba un token con `iat` truncado hacia abajo, que quedaba *antes* de `tokensValidosDesde` — el usuario recién creado no podía usar su propio token recién emitido. Truncar `tokensValidosDesde` a segundos (`ChronoUnit.SECONDS`) arregló ese caso, pero dejó el problema simétrico en el propio cambio de contraseña: un token emitido en el mismo segundo del cambio podía seguir pareciendo válido (o inválido, según el orden exacto), una ventana de carrera real de hasta un segundo — inaceptable para una función cuyo propósito es invalidar de inmediato.

Se descartó el enfoque de timestamp por completo y se reemplazó por un **contador de generación** (`Usuario.tokenGeneracion`, `int`, empieza en 0): cada token lleva grabado el valor al emitirse (claim `"gen"`, `JwtService`), `JwtAuthenticationFilter`/`AuthService.refrescar` comparan por igualdad exacta, y `cambiarPassword` incrementa el contador. Sin ninguna dependencia del reloj, sin ventana de carrera. Como la migración `V12` (columna `tokens_validos_desde`) **ya se había aplicado sola a la base de datos de desarrollo** — hay un backend corriendo en segundo plano de una sesión anterior con recarga automática de Spring DevTools, que reaplica migraciones nuevas en cuanto detecta el archivo — no se tocó `V12` (nunca se edita una migración ya aplicada, ver `HANDOFF.md`/convención general del proyecto). Se agregó `V13__usuario_token_generacion.sql`, que agrega `token_generacion` y elimina `tokens_validos_desde` en el mismo paso.

**2. Bloqueo optimista real en los 4 formularios de fase.** El pedido llegó con el diagnóstico ya hecho y verificado por el usuario: `@Version` existía en las 4 entidades desde Sprint 4, `GlobalExceptionHandler` ya traducía `OptimisticLockingFailureException` a 409, pero ningún `Request` mandaba la versión editada — el escenario real (dos personas de un equipo de estudiantes abren la misma sub-fase, una guarda, la otra guarda cinco minutos después) pasaba sin ningún conflicto, ganando en silencio quien guardara último. Diseño dado: `version` opcional (nullable) en los 4 `Request`/`Response`, chequeo antes de escribir nada (incluidas las listas hijas de 1.1/2.1/2.2, que se borran e insertan de nuevo en cada guardado), mismo 409 "Conflicto de edición" ya existente.

Una precisión sobre el pedido: pedía explícitamente `Long version`, pero el `@Version` real de las 4 entidades es sobre `actualizado_en` (`OffsetDateTime`), no un contador — se usó el tipo real de la columna en vez de forzar un `Long` y agregar una columna nueva a las 4 tablas, que hubiera sido una migración no pedida y una segunda fuente de verdad sobre el mismo bloqueo.

**Segundo bug de precisión encontrado en el camino, del mismo origen que el del punto 1 (Postgres vs. reloj de la JVM):** el primer intento devolvía en el `Response` el `actualizado_en` tal cual quedaba en el objeto Java después de `save()`, con la precisión completa del reloj (7 dígitos decimales en las pruebas, en Windows). Postgres redondea `TIMESTAMPTZ` a microsegundos al guardar, así que la próxima vez que se leía la fila desde la base, el valor no coincidía con el que se había devuelto — el segundo `PUT`, mandando exactamente la versión que el primero acababa de devolver, fallaba con 409 en vez de 200. Se agregó `@PersistenceContext EntityManager` a los 4 servicios y, después de `saveAndFlush(...)`, un `entityManager.refresh(entidad)` para forzar la relectura real de la fila antes de armar la respuesta — ahora la versión que se devuelve es exactamente la que quedó persistida, no la que Hibernate tenía en memoria antes del redondeo.

**Voseo de paso:** al tocar `GlobalExceptionHandler` para el 409 de "Conflicto de edición" (el mismo que usa esta función), se encontró que su mensaje ("Volvé a cargarlo e intentá de nuevo") estaba en voseo — colado desde antes de que se estableciera la convención de tuteo el 7 de septiembre por la mañana, y no cubierto por esa revisión porque no era parte de `AutoBloqueoSuperadminException`. Corregido a tuteo de paso. También se corrigió una segunda instancia encontrada por el mismo motivo: `BalanceMinimoRolException` ("agregá o invitá a otra persona"), de la sesión del 3 de septiembre, tampoco cubierta por la revisión del 7. Ninguna de las dos tenía un test que afirmara sobre el texto exacto.

183/183 tests pasando (16 nuevos: 5 en `AuthControllerTest` para `cambiar-password` — éxito con invalidación del access token viejo confirmada, actual incorrecta, nueva no cumple la política, nueva igual a la actual, sin token —, 2 en `ConocimientoControllerTest` y 1 en `AlcanceControllerTest` para el bloqueo optimista real — versión correcta funciona y sube, versión vieja reusada da 409 sin alterar datos ni listas hijas, `version: null` nunca compara aunque ya exista una versión previa), verificado con `mvn clean test` desde cero. No se duplicó el mismo test de versión para los 4 formularios — se cubrieron a fondo los dos que tienen lista hija (`entorno-externo`, `alcance-objetivo`), que es el caso que de verdad puede salir mal; los otros dos comparten servicio con la misma lógica y ya se ejercitan en los tests existentes de cada uno.

Verificación manual contra la app real (el backend en segundo plano ya mencionado, que recargó solo con cada cambio): `cambiar-password` de punta a punta con una cuenta descartable — login, cambio, confirmación de que el access token viejo ahora da 401, login con la nueva contraseña funciona, e intento con la actual incorrecta da 401; y el bloqueo optimista sobre un `entorno-externo` real — `PUT` con `version: null`, `PUT` con la versión correcta (sube), `PUT` reusando la versión vieja (409, con el `title` "Conflicto de edición" intacto).

`HANDOFF.md` ganó: el endpoint nuevo en la tabla de Autenticación con la explicación completa de la decisión de invalidar sesiones y el porqué del contador en vez del timestamp; y una actualización a la sección "Concurrencia" de §13 explicando por qué el `@Version` no servía en la práctica y el detalle del `entityManager.refresh` para la precisión. No se tocó `GUIA_ENDPOINTS_FRONTEND.md` ni el repo del frontend en esta nota — pendiente para cuando se pida explícitamente, como en la tanda anterior.

Pendiente inmediato: sin commit — dos migraciones nuevas (`V12`, `V13`), la entidad `Usuario` y varios servicios/DTOs modificados, dos excepciones nuevas, y los archivos de test tocados quedan para que el usuario los suba.

---

**Sesión del 8 de septiembre — fix del smoke test de CI, y cuatro correcciones puntuales reportadas por el usuario (probablemente vía el lado del frontend, mismo patrón que las sesiones anteriores).**

**CI roto por el propio mecanismo de rescate de la sesión anterior.** El usuario avisó que el smoke test de `docker-build-smoke-test` (`.github/workflows/ci.yaml`) empezó a fallar en su último commit: `AdminBootstrapRunner` (agregado el 7 de septiembre) corta el arranque a propósito si no hay ningún SUPERADMIN activo y tampoco hay configuración de rescate — exactamente el escenario del smoke test, que levanta el contenedor sin perfil `dev` y sin esas variables. No es una regresión: es el comportamiento "break-glass" funcionando como se diseñó, solo que el CI no lo tenía contemplado. Se agregaron `BOOTSTRAP_ADMIN_EMAIL`/`BOOTSTRAP_ADMIN_PASSWORD` (credenciales descartables) al paso `docker run` del workflow. Verificado localmente reproduciendo el escenario exacto (imagen construida desde cero, Postgres limpio, mismas variables): arrancó y el log confirmó `SUPERADMIN creado por bootstrap de rescate` — de paso, primera vez que se ejercita en vivo el camino de creación del runner (antes solo tenía cobertura de tests unitarios).

**Las cuatro correcciones, con el diagnóstico ya dado por el usuario en cada caso:**

1. **`GET /proyectos/{id}/evaluaciones` no exigía revisor.** Tenía `@proyectoSecurity.esMiembro`, el `POST` ya tenía `esRevisor` desde el diseño original — se cambió el `GET` al mismo chequeo. Reportado explícitamente como el único de los cuatro con impacto real de privacidad (un operativo podía leer las notas de sus compañeros).
2. **`POST /diccionario` daba 500 en vez de 400 con multipart mal formado o `categoria` inválida.** Se reprodujeron los tres casos contra la app real antes de arreglar nada, para confirmar la excepción exacta detrás de cada uno (no asumir): sin `Content-Type` multipart → `HttpMediaTypeNotSupportedException`; multipart sin campos → `MissingServletRequestParameterException`; `categoria` fuera del enum → `MethodArgumentTypeMismatchException`. Las tres son excepciones estándar de Spring MVC que, sin un `@ExceptionHandler` propio, caen en el catch-all genérico agregado el 7 de septiembre — porque `GlobalExceptionHandler` no extiende `ResponseEntityExceptionHandler`, así que Spring nunca les aplica su status por defecto. Se agregaron los tres handlers, mapeados a 400. Es un hallazgo transversal, no específico de `/diccionario` — cualquier otro endpoint con `@RequestParam` tenía el mismo problema latente.
3. **`POST /proyectos/{id}/evaluaciones` con `usuarioId` inexistente daba 500.** `evaluacion.usuario_id` tiene FK a `usuario(id)` sin `ON DELETE`; el servicio insertaba directo sin validar, Postgres rechazaba con `DataIntegrityViolationException` sin controlar. Se agregó la misma validación que ya existe en `ProyectoService.validarUsuarioExiste` (`existsById` + `UsuarioNoEncontradoException`, 404).
4. **El `Content-Disposition` de `/diccionario/{id}/download` bajaba el archivo sin extensión.** Usaba `documento.getNombre()` (nombre visible elegido al subir, sin relación necesaria con el nombre real del archivo) tal cual. Se agregó `nombre_archivo_original` (migración `V14`, nullable) para guardar `archivo.getOriginalFilename()` al subir, y la descarga arma el nombre como `nombre + "." + extensión-del-original`. Filas `DOCUMENTO` subidas antes de esta migración no tienen esa columna — la descarga cae al comportamiento anterior (sin extensión) solo para esas, sin romper nada retroactivo.

189/189 tests pasando (6 nuevos: 2 en `EvaluacionControllerTest` para el cambio de `esMiembro` a `esRevisor` — revisor sigue viendo, operativo ahora 403 — más 1 para el `usuarioId` inexistente; 4 en `DiccionarioControllerTest` — los tres casos de 500→400, y la extensión correcta en el `Content-Disposition`), verificado con `mvn clean test` desde cero. Verificación manual completa contra la app real reiniciada con el código nuevo, usando Python `requests` (el patrón ya establecido en sesiones anteriores, dado que `curl -F ... ;type=...` falla de forma poco confiable en esta máquina): los cuatro casos confirmados con las respuestas exactas esperadas — incluido un error propio en la primera pasada del caso 1 (probé con el token de SUPERADMIN en vez de un operativo real; SUPERADMIN nunca pasa por el chequeo de rol de proyecto, así que dio 200 y pareció que el fix no funcionaba — corregido probando con un usuario operativo real, ahí sí dio 403).

`HANDOFF.md` ganó: nota sobre `GET/POST /evaluaciones` exigiendo revisor y el 404 de `usuarioId` inexistente en la tabla de "Otros" endpoints; una actualización a "Manejo de errores" en §13 explicando el efecto colateral del catch-all sobre excepciones estándar de Spring MVC (para que la próxima vez que aparezca un 500 raro, se piense en esto primero); y una nota sobre la columna `nombre_archivo_original` en la entrada de `/diccionario`.

Pendiente inmediato: sin commit — el fix de CI, tres archivos de servicio/controller modificados, una migración nueva (`V14`), y los archivos de test tocados quedan para que el usuario los suba.

---

**Mismo día, tras las cuatro correcciones anteriores: dos hallazgos más, también con el diagnóstico ya dado por el usuario.**

**1. `PUT /proyectos/{id}/miembros/{usuarioId}` no exigía revisor ni prohibía el auto-cambio.** El `@PreAuthorize` era `esMiembro` (cualquier miembro, incluido un operativo, podía cambiarle el rol a cualquiera, incluido a sí mismo) — se cambió a `esRevisor`. Se agregó además una restricción nueva, no pedida como "arreglar un 500" sino como regla de negocio: ni un revisor puede cambiarse su propio rol por este endpoint (`CambioRolPropioException`, 409) — mismo espíritu que el guard de auto-bloqueo de SUPERADMIN pero a nivel de rol de proyecto. Al escribir los tests apareció que el test existente `noSePuedeRomperElBalanceMinimoDeRoles` degradaba al único revisor usando su propio token — con la regla nueva, ese caso ahora da 409 por el motivo equivocado (auto-cambio, no balance mínimo). Se corrigió usando un SUPERADMIN para esa llamada puntual, así el test vuelve a aislar el guard que dice probar; se agregó un test nuevo (`revisorNoPuedeCambiarsePropioRol`) que exercita el auto-cambio de verdad, confirmando además que un revisor sí puede cambiarle el rol a un compañero revisor. El otro test de miembros (`agregarMiembroDuplicadoConflicto_cambiarRol_quitarMiembro`) también se rompía porque su creador era operativo (SENIOR) — se le agregó un revisor al escenario para que el `PUT` tenga permiso.

**2. No existía forma de cancelar una invitación pendiente.** Solo aceptar/rechazar, y solo del lado del invitado — una invitación mandada por error quedaba viva hasta que el otro la resolviera. Se agregó `DELETE /invitaciones/{id}`, mismo nivel de permiso que crearla (`esMiembroDeInvitacion`, un método nuevo en `ProyectoSecurity` que resuelve el `proyectoId` de la invitación y delega en `esMiembro`, mismo patrón que `esMiembroDeEvidencia`/`esMiembroDeRiesgo`) — cualquier miembro del proyecto puede cancelar, no solo quien la mandó, para no bloquearse si esa persona ya no está disponible. Reutiliza `InvitacionYaRespondidaException` (409) si la invitación ya no está `PENDIENTE`.

194/194 tests pasando (5 nuevos: 2 en `ProyectoControllerTest` — auto-cambio bloqueado y confirmación de que sí funciona sobre otro revisor, más el test de "operativo no puede" —, 3 en `InvitacionControllerTest` — cancelar pendiente la borra, cancelar una ya respondida da 409, cancelar siendo ajeno al proyecto da 403), verificado con `mvn clean test` desde cero. Verificación manual completa contra la app real reiniciada con el código nuevo: los dos hallazgos confirmados con las respuestas exactas esperadas (403/409/200 para el cambio de rol según quién y sobre quién; 204/0 restantes para cancelar una invitación pendiente).

`HANDOFF.md` ganó: nota sobre `PUT /proyectos/{id}/miembros` exigiendo revisor y prohibiendo auto-cambio, y `DELETE /invitaciones/{id}` en la tabla del módulo de invitaciones con su nota de diseño.

Pendiente inmediato: sin commit — se suma a lo ya pendiente de esta sesión (fix de CI, las cuatro correcciones anteriores). Nada bloqueado por IA/GCP ni por ninguna decisión externa.

---

**Sesión del 9 de septiembre — dos correcciones en `materialidad`/`naturaleza_entidad`, reportadas desde el frontend con el diagnóstico exacto ya dado por el usuario.** Antes de esta sesión el usuario confirmó que todo lo de las sesiones del 7-8 de septiembre ya había sido subido (commit `8dbeb88`, "Invitaciones").

**1 (grave). `materialidad.porcentaje_seleccionado`/`porcentaje_desempeno` no podían guardar porcentajes decimales.** Las dos columnas eran `NUMERIC(5,2)`, pero el valor viaja en fracción (0.015 = 1,5 %), como documenta el propio comentario de `MaterialidadService` — con `scale = 2` una fracción solo puede representar porcentajes enteros: 0.015 se guardaba como 0.02 (2 %), 0.0075 como 0.01 (1 %). El usuario ya había reproducido el bug releyendo con `GET` después de cada `PUT` (no con la respuesta del `PUT`, que hace eco de la entidad en memoria sin truncar — ver el punto siguiente) y trajo la tabla exacta de casos. Importa porque 1,5 % es un porcentaje de materialidad estándar y la materialidad determina el tamaño de muestra y qué cuenta como incorrección — no es redondeo cosmético, cambia el resultado de la auditoría. Efecto colateral que el usuario también señaló: como `valorCalculado` se calcula del valor sin truncar de la request mientras que el porcentaje persistido sí quedaba truncado, la fila guardada terminaba internamente contradictoria (ej. `porcentaje = 0.02` pero `valorCalculado` = 1,5 % de la base, no 2 %). Arreglo sugerido por el usuario, implementado tal cual: migración `V15__materialidad_porcentaje_precision.sql` amplía ambas columnas a `NUMERIC(5,4)`; `Materialidad.java` actualiza `precision`/`scale` en las anotaciones `@Column`. El contrato de la API no cambia. Las filas ya guardadas quedan con el valor truncado por el bug — no se puede recuperar el original a partir de lo persistido; el usuario ya sabía esto y no tiene datos de prueba que le importen.

**2. `naturaleza_entidad.estructura_propiedad` era `VARCHAR(60)`**, mientras sus dos hermanas de la misma tabla (`actividad_principal`, `principales_clientes`) ya eran `TEXT` — 60 caracteres no alcanzan para describir la estructura de propiedad de una sociedad (el ejemplo del usuario, "Sociedad anónima con capital dividido en acciones ordinarias", son exactamente 60). El usuario había puesto un parche del lado del frontend (control de una línea con contador) y dejó la decisión de pasar a `TEXT` para esta sesión; se decidió que sí — no hay ninguna razón de dominio para el límite de 60, y coincide con sus hermanas. Migración `V16__naturaleza_entidad_estructura_propiedad_text.sql`; `NaturalezaEntidad.java` pierde el `length = 60` de la anotación. **El usuario puede devolver el campo del frontend a un textarea sin el límite.**

El diagnóstico del punto 3 del reporte del usuario (por qué no se detectó antes: `MaterialidadService.responder()` devuelve la entidad en memoria después de `save()`, no releída de la base, así que el `PUT` hace eco del valor sin truncar y el desvío solo aparecía al recargar) era contexto, no un pedido — ya lo había corregido del lado del frontend (releer con `GET`). Se documentó en `HANDOFF.md` como riesgo transversal (cualquier columna más angosta que el dato entrante puede producir el mismo desajuste en otro servicio que no relea antes de responder), sin refactorizar los demás servicios — fuera de alcance de lo pedido.

Tests nuevos: `MaterialidadControllerTest.porcentajesFraccionariosNoSeTruncanAlPersistir` (guarda 0.015/0.0075, relee con `GET`, confirma que no se truncan y que `valorCalculado`/`valorDesempenoCalculado` son consistentes con el porcentaje persistido) y `ConocimientoControllerTest.estructuraPropiedadAceptaMasDe60Caracteres` (guarda y relee una descripción de más de 60 caracteres). Verificado con `mvn clean test` desde cero. Verificación manual pendiente contra la app real corriendo — ver el resultado en el resto de esta sesión.

`HANDOFF.md` ganó tres notas nuevas en "Contenido de fases": el bug de precisión de `materialidad` con el arreglo aplicado, el riesgo transversal de respuestas de `PUT` no reflejando lo persistido, y el cambio de `estructura_propiedad` a `TEXT`.

Pendiente inmediato: sin commit — dos migraciones nuevas (`V15`, `V16`), dos entidades y dos archivos de test tocados quedan para que el usuario los suba.

---

**Sesión del 10 de septiembre — escenarios de casos de uso y diagramas UML actualizados para la tesis (sin cambios de código).** Antes de esta sesión el usuario subió todo lo del 9 de septiembre (`35f3bad`). El informe de avance de Taller de Grado II (norma `INS-Nor-01`, Apéndice C, Actividad 2) pide «el diseño de interfaces junto con el escenario de casos de uso (la interfaz es la respuesta del sistema a las interacciones del usuario)». El documento se armó a partir del sistema real (backend y frontend), no de los documentos de diseño de mayo:
- **Casos de uso:** 41 (37 implementados y 4 por implementar, los de IA), en formato expandido de dos columnas (Larman); cada respuesta del sistema cita su figura del maquetado (13–34, 32b).
- **Actores:** con los nombres de los roles implementados, más una tabla de equivalencia con los actores del diseño inicial (decisión del usuario).
- **Resto del documento:** flujos alternos comunes (FA-1 a FA-6), catálogo, anexo de trazabilidad RF-01..13 / HU-01..23 → CU y anexo de correspondencia con los 80 servicios de la API (77 cubiertos por algún CU y 3 solo API, justificados).
- **Diagramas actualizados:** a pedido del usuario se rehicieron también los demás UML de la tesis que ya no calzaban con lo implementado:
  - clases: 6 diagramas desde las 28 entidades JPA reales;
  - secuencia de IA/RAG: diseño de `HANDOFF.md` §7, por implementar;
  - secuencia del MPA: flujo real con Apache POI, borrador y versión final;
  - despliegue: arquitectura objetivo de `HANDOFF.md` §2–3.

  Cada figura lleva un párrafo con lo que cambió respecto de la versión de diseño.
- **Fuentes y generación:** las fuentes están en `docs/tesis/`, con un README que explica cómo regenerar.
  - `datos/` es la fuente única: los códigos CU se asignan por orden y en los textos se citan como `{cu:id}`.
  - `uml/` tiene los diagramas escritos a mano.
  - `generar.py` renderiza con PlantUML 1.2026.8 (motor smetana, sin Graphviz) y arma el `.docx` con python-docx en el formato de la tesis (Times New Roman 12, 1,5, tablas y figuras APA 7).
  - Valida referencias cruzadas, cobertura de la API contra los `*Controller.java` y figuras citadas.
- **Entregable y verificación:** `C:\Users\andre\Downloads\SAD-UCB_Escenarios_casos_de_uso_y_UML.docx`. Se verificó abriéndolo con Word (exportación a PDF sin pedido de reparación) y revisando las páginas renderizadas. Todas las figuras quedan a una escala ≥ 0,63, es decir, con letra efectiva de 8 pt o más.
- **Al implementar la IA:** actualizar `datos/m2_admin.py` y `datos/m6_fase4.py` (cambiar `estado` y pasar `endpoints_planeados` a `endpoints`) y `uml/secuencia_ia.puml`, y regenerar.
- **Hallazgos de paso, sin corregir porque no se pidió:**
  - `MuestreoService.java:275` responde «Ejecutá el muestreo antes de confirmarlo.», en voseo, contra la convención de tuteo de `HANDOFF.md` §15.
  - El texto del C4 de componentes del documento de tesis también quedó desactualizado ("4 fases", "Rollback", "Estudiante o Docente"), y la Actividad 3 del mismo informe pide C4 con sus cuatro niveles.

Pendiente inmediato: sin commit — `docs/tesis/` queda para que el usuario decida si lo sube.

**Misma sesión — versión resumida.** El usuario pidió un producto mucho más corto y general: con el detallado, la tesis rondaría las 200 páginas, y el tutor pidió que no fueran excesivas. Se agregaron `generar_resumen.py` y `datos/resumen.py`:
- **Casos de uso:** 12 generales, 9 con escenario compacto. Hallazgos, evaluación del equipo y asistencia de IA van descritos en un párrafo; la IA se modela como «extend» de riesgos y de muestreo.
- **Figuras:** 5, que reemplazan 1 a 1 las Figuras 5 a 9 del documento de tesis: casos de uso, clases del dominio simplificado, secuencia de IA, secuencia del MPA y despliegue. Así los UML no suman páginas netas.
- **Resultado:** 16 páginas, con todas las figuras a escala ≥ 0,67.

Entregable: `Downloads\SAD-UCB_Casos_de_uso_y_UML_resumen.docx`. El detallado de 81 páginas (`generar.py`) queda solo como referencia.

**Ajuste pedido por el usuario (misma sesión):**
- **Superadministrador:** sus funciones se separaron en 4 casos de uso: cuentas, diccionario, supervisar y eliminar proyectos, y cargar la base normativa de la IA. En total quedan 15 casos de uso y 12 escenarios.
- **Redacción:** todo va en presente, como descripción del sistema completo, sin marcas de "por implementar" para la IA ni para el despliegue. El estado real de implementación sigue en este archivo, no en el documento de tesis.
- **Despliegue:** se agregó Firebase Hosting para el frontend. Es una recomendación mía, porque el hosting del SPA seguía sin decidir (ver `NEXT_STEPS.md` del frontend, Tanda D); el usuario debe confirmarla.
- **Resultado:** 17 páginas. Entregable: `Downloads\SAD-UCB_Casos_de_uso_y_UML_resumen_v2.docx`.

**Sesión del 11 de septiembre — base de conocimiento de la IA desde el diccionario, y documento de tesis v4.**

El usuario preguntó dónde se gestionan los documentos que usa el RAG. Se aclaró que solo la base normativa (las NIA) necesita gestión, porque los datos del proyecto los arma el backend en cada consulta. El usuario eligió gestionarla desde el frontend, reusando el diccionario, aprobó la `V17` y pidió implementarlo ya. Sobre el hosting confirmó dejar todo en Google (backend, IA y base) con Firebase Hosting para el frontend; se descartó Neon.

Backend:
- `V17__diccionario_documento_base_ia.sql`: `diccionario_documento.estado_ia` (`NULL`/`INDEXANDO`/`INDEXADO`/`ERROR`) y `fragmentos_ia`; `nia_fragmento.documento_id` NOT NULL con `ON DELETE CASCADE`.
- `shared/ia/`: `IaClient`, `HttpIaClient` (RestClient sobre el cliente HTTP del JDK en HTTP/1.1), `IaNoConfiguradaClient`, `IaProperties` y `IaClientConfig`.
- `DiccionarioIaService` + `POST/DELETE /api/v1/diccionario/{id}/ia` (SUPERADMIN). `DiccionarioDocumentoResponse` gana `admiteIa`, `estadoIa` y `fragmentosIa`. El mapa de MIME por extensión pasó del service a la entidad (`tipoMimeEfectivo()`, `admiteIa()`), sin cambiar la descarga.
- `GlobalExceptionHandler`: `IaNoDisponibleException` → 503 y `DocumentoNoProcesableException` → 400.
- `HANDOFF.md` §7: contrato nuevo del servicio de IA y nota `[ACTUALIZACIÓN 2026-09-11]`, que incluye el modelo de embeddings multilingüe.
- **Tests:** 209/209 con `mvn clean test` desde cero. Hay 13 nuevos: 4 en `DiccionarioControllerTest`, sin IA configurada, y 9 en `DiccionarioIaControllerTest`, contra un servidor HTTP del JDK que hace de servicio de IA. Cubren el multipart real, 500→503, 422→400 con el motivo, el timeout, la reindexación y el retiro.
- **Verificación manual** con curl contra la app real (perfil dev + IA falsa en Python en `:8099`):
  - Flyway aplicó la `V17` en la base de Docker.
  - `admiteIa` es correcto: PDF sí; Excel y video no.
  - Incorporar deja el documento en `INDEXADO` con fragmentos, y el multipart llega con `Transfer-Encoding: chunked`.
  - Un PDF rechazado por la IA da 400 con el detail en UTF-8; Excel y video, 400 sin llamar a la IA.
  - Un usuario normal recibe 403 en POST/DELETE, pero ve el estado.
  - Retirar hace llegar el DELETE a la IA, y borrar el documento borra sus fragmentos por la cascada.
  - Con la IA caída se obtiene 503 y `ERROR`, que se limpia sin la IA.
  - Limpieza: se borraron los documentos de prueba y se desactivaron dos cuentas `prueba-ia-*@ucb.edu.bo` (borrado lógico).

Frontend (repo aparte): `BaseIaDocumento.vue` en la tarjeta del diccionario, cliente con `TIMEOUT_IA_MS` (6 min) y 448 tests. Detalle en su `NEXT_STEPS.md`.

Documento de tesis v4 (`Downloads\SAD-UCB_Casos_de_uso_y_UML_resumen_v4.docx`), con los cambios que pidió el usuario. El v3 de la misma mañana quedó como intermedio: estaba abierto en Word y no se podía sobrescribir.
- Escenarios de los 15 casos de uso. Se agregaron CU-13 (hallazgos), CU-14 (evaluación) y CU-15 (asistencia de IA); este último detalla el enmascaramiento: qué se enmascara, la tabla de correspondencias en memoria y la restitución.
- El CU-05 pasa a llamarse "Gestionar la base normativa de la IA" y se hace desde el diccionario.
- Diagrama de casos de uso sin cruces: actores apilados con generalizaciones `-left-`/`-right-` y la extensión a la derecha. El orden vive en `datos/resumen.py` (`ORDEN_ACTORES`, `ORDEN_DIAGRAMA`).
- Diagrama de clases detallado en tres vistas (`uml/resumen_clases_1..3.puml`), con atributos y enumeraciones, a escala 0,69–0,72. Reemplaza al `resumen_clases.puml` único.
- Secuencia de IA con el enmascaramiento explícito y una nota RNF-07.
- Resultado: 16 tablas y 7 figuras. No se exportó a PDF con Word porque el usuario cortó esa automatización; se verificó con python-docx y mirando cada PNG. El detallado (`generar.py`) valida sin errores: 82 servicios, 79 cubiertos y 3 solo API.

Hallazgos de paso:
- `DELETE /usuarios/` daba 500. Se corrigió al final de la sesión, a pedido del usuario (ver abajo).
- Sin corregir: en el frontend, `type-check` y `lint` fallan por errores previos en `ErrorDeCarga.spec.ts`, `EstadoVacio.spec.ts` y `escapeEnDialogos.spec.ts` (ya estaban en `526862f`), así que `npm run build` falla por ellos.

Pendiente inmediato: los commits del usuario en los dos repos. La app quedó detenida; la base de Docker sigue corriendo.

**Misma sesión — 404, 405 y 400 en vez de 500.** El usuario pidió corregir el 500 de `DELETE /usuarios/`. La traza mostró que la causa no era el método: desde Spring 6 la barra final ya no equivale a la ruta sin ella, así que `/usuarios/` no coincide con ningún endpoint y Spring la busca como recurso estático (`NoResourceFoundException`). Cualquier ruta inexistente daba 500 a un usuario autenticado.

Se agregaron tres handlers en `GlobalExceptionHandler`, de la misma familia que los del 2026-09-08:
- `NoResourceFoundException` → 404 "Ruta inexistente", con la ruta pedida en el detalle.
- `HttpRequestMethodNotSupportedException` → 405 "Método no permitido", con el encabezado `Allow`.
- `HttpMessageNotReadableException` (JSON mal formado) → 400 "Cuerpo inválido".

**Tests:** los tres casos daban 500, confirmado corriendo `ErroresDeSpringMvcTest` antes del arreglo. 212/212 con `mvn clean test` desde cero.

**Verificación manual** con curl contra la app real:
- `DELETE /usuarios/` → 404.
- `DELETE /usuarios` → 405, con `Allow: POST, GET`.
- `GET /api/v1/no-existe` → 404.
- Login con el JSON cortado → 400.
- Lo demás sigue igual: una ruta inexistente sin sesión da 401, la contraseña incorrecta da 401 y una ruta normal da 200.
- Ningún "Error no controlado" en el log de la corrida.

La app quedó detenida.

**Misma sesión — correcciones de consistencia del documento de tesis.** El usuario dejó el perfil T2 en la raíz del repo (`Avilés_Camacho_Andrés_T2_Perfil.pdf`, sin versionar). Pidió detectar lo que no coincide con el sistema, cambiando solo la redacción de requerimientos e historias de usuario y sin mencionar cambios.

El entregable es `Downloads\SAD-UCB_Correcciones_de_consistencia.docx`, generado por un script del scratchpad. Para cada apartado da el subtítulo real y el texto recomendado, e incluye las tablas RF, RNF y HU completas y las figuras nuevas.

Cambios en `docs/tesis`:
- **CU-05:** pasa a llamarse «Gestionar la base de conocimientos de la IA», como el objetivo 3, y cita HU-22, que ahora describe esa función.
- **`datos/resumen.py`:**
  - cita el maquetado con la numeración de la tesis (Figuras 15 a 37), respetando el orden en que las pantallas están en el documento: 34 carga de población, 35 configuración de muestreo, 36 resultado de la muestra y 37 población importada;
  - sus textos no aluden a versiones anteriores del diseño;
  - la tabla de actores usa la columna «Correspondencia en la cátedra».
- **Referencias de los escenarios revisadas una a una:** HU-03 (definición del encargo) pasó de CU-07 a CU-06, CU-04 cita HU-20 por el registro de la eliminación en la bitácora y CU-01 cita las Figuras 15 a 17 y 30. Con eso, los 13 RF y las 23 HU quedan citados por algún caso de uso.
- **Las quince tablas de escenarios (13 a 27) van completas en el documento de correcciones**, generadas desde `datos/resumen.py`, en vez de una lista de reemplazos de números de figura.
- **Modelo C4 nuevo:** `c4/workspace.dsl`, en Structurizr DSL, que es la herramienta con la que el usuario hizo los diagramas originales. Se valida con `structurizr-cli` y se exporta desde Structurizr Lite; el comando está en el README. El nivel 4 son los diagramas de clases.

Pendiente del usuario:
- aplicar las correcciones en el documento;
- rehacer el BPMN en Bizagi, sin habilitación secuencial de fases;
- confirmar con la cátedra las NIA del alcance (315, 320, 330, 500 y 530).

También se regeneró la Figura 2 («Propuesta de solución») con el texto de las correcciones. La genera `docs/tesis/figura_propuesta.py`, con Pillow y la fuente Calibri de Windows, y la deja en `build/figuras/`.

**Sesión 16 de septiembre — mensajes de error sin detalles internos (hecho desde la sesión del frontend).** El usuario pidió, por seguridad, que el mensaje del frontend sin conexión dejara de decir "¿El backend está corriendo en :8080?", y después que se corrigiera lo mismo en los mensajes que genera este backend. Se editó este repo directamente; `GlobalExceptionHandler.java` no tenía cambios pendientes de otra sesión.

Cambios en `GlobalExceptionHandler` (con una nota del criterio sobre la clase):
- `MissingServletRequestParameterException`: de "Required request parameter 'nombre' for method parameter type String is not present" a "Falta el parámetro 'nombre'.";
- `HttpMediaTypeNotSupportedException`: de "Content-Type '…' is not supported" a "El formato de la petición no es el que espera esta operación.";
- `MethodArgumentTypeMismatchException`: ya no repite el valor recibido ("El parámetro 'categoria' tiene un valor inválido.");
- `NoResourceFoundException`: ya no repite la ruta pedida ("La ruta solicitada no existe."); se quitó el `HttpServletRequest` que solo servía para eso;
- `HttpRequestMethodNotSupportedException`: "Esta operación no admite el método utilizado." (sigue mandando el encabezado `Allow`);
- el catch-all del 500: "contactá" → "contacta".

Dos más, encontrados revisando los mensajes de todas las excepciones:
- **`ArchivoNoEncontradoException` devolvía la ruta interna del archivo en el storage.** Ahora el mensaje es "No se encontró el archivo solicitado." y la ruta queda en `getRutaObjeto()`; el handler la deja en el log con `log.warn`, que es donde sirve;
- `JwtService`: un token del tipo equivocado decía qué tipo esperaba. Ahora usa el mismo "El token es inválido o expiró" que un token inválido o vencido.

Tests: `ErroresDeSpringMvcTest` ya no espera la ruta en la respuesta, y suma tres casos (parámetro faltante, tipo de contenido y valor inválido) que fallan si vuelve a filtrarse el mensaje de Spring o el valor recibido. `ArchivoNoEncontradoExceptionTest` es nuevo. **Suite completa: 216 tests, 0 fallos.** Verificado también contra la app en vivo: `devtools` la reinició al recompilar y los seis casos responden los mensajes nuevos.

Quedó anotado en deuda técnica lo que no se tocó a propósito: la enumeración de correos en registro e invitaciones (decisión de producto) y los mensajes de validación en inglés.

**Misma fecha, después del commit `94e6dcc` — emails sin distinción de mayúsculas.** El usuario preguntó si se comprueba que un correo ya tenga cuenta. Sí se comprobaba (`existsByEmail` en el registro y en el alta y edición por SUPERADMIN, más el `UNIQUE` de `usuario.email`), pero comparando el texto exacto: «ana@ucb.edu.bo» y «Ana@ucb.edu.bo» podían ser dos cuentas, el login fallaba con otra capitalización que la del registro y una invitación respondía que el correo no tenía cuenta. El usuario pidió corregirlo como fuera más conveniente.

- **`common/Emails.normalizar`:** sin espacios alrededor y en minúsculas, con `Locale.ROOT`.
- **Dónde se aplica:** en el constructor compacto de `RegisterRequest`, `LoginRequest`, `UsuarioCreateRequest`, `UsuarioUpdateRequest` e `InvitacionRequest`, así que la validación y los servicios ya reciben el email normalizado y las consultas por email exacto siguen sirviendo. También en `Usuario.setEmail`, que reemplaza al setter de Lombok para cubrir cualquier otro camino, y en el email de configuración de `AdminBootstrapRunner`.
- **`V18__usuario_email_normalizado.sql`:**
  - se detiene con un mensaje claro si dos cuentas solo difieren en mayúsculas o espacios, porque unificarlas es una decisión humana;
  - normaliza los emails existentes: en la base local eran 5 de 130, sin choques;
  - crea `usuario_email_lower_key`, un índice único sobre `lower(email)`. Se conserva `usuario_email_key`, que es el índice de las búsquedas exactas.
- **Registros simultáneos:** los dos pasan el `existsByEmail` y el segundo choca con el índice al insertar. `GlobalExceptionHandler` ahora traduce esa `DataIntegrityViolationException` (constraint `usuario_email_key` o `usuario_email_lower_key`) al mismo 409 «Email duplicado». Cualquier otra violación de integridad sigue yendo al 500 genérico.
- **Tests:** 10 nuevos.
  - `EmailsTest`;
  - en `AuthControllerTest`: registro con mayúsculas y espacios, login con otra capitalización, duplicado con otra capitalización, y el 409 del índice (se inserta por SQL una fila en mayúsculas para que `existsByEmail` no la vea, sin depender del timing);
  - en `UsuarioControllerTest`: alta duplicada y edición del propio email en mayúsculas;
  - en `InvitacionControllerTest`: invitación con otra capitalización;
  - en `AdminBootstrapRunnerTest`: email de configuración con mayúsculas.
  
  **Suite completa: 226 tests, 0 fallos.** En los logs del test del índice se ve el choque real con `usuario_email_lower_key`.
- **Verificación en vivo:** V18 quedó aplicada en la base local (0 emails sin normalizar, los dos índices presentes) y el login con `"  ADMIN@UCB.EDU.BO "` responde 200.
- **El frontend no necesita cambios:** normalizar es responsabilidad del backend.

### Sesión 16 de septiembre — caché de membresía sin invalidar (hecho desde la sesión del frontend)

Lo encontró el frontend al arreglar un bug suyo: abrir la notificación de una invitación llevaba al detalle del proyecto y daba 403. Ahora se responde en un diálogo, y aceptar lleva al proyecto. **Pero aterrizaba igual en 403:** la lista de notificaciones ya había pedido el proyecto (para mostrar su nombre) cuando la persona todavía no era miembro, y ese "no es miembro" quedaba cacheado 60 s. Por API, sin consultar el proyecto antes de aceptar, entraba directo: eso lo aisló.

- **Causa:** `ProyectoMembresiaCache.rolDe` es `@Cacheable` (Caffeine, TTL 60 s) y **ningún código invalidaba la caché**. Además del caso de la invitación:
  - un miembro quitado conservaba el acceso hasta un minuto (lo más serio);
  - un rol cambiado seguía rigiendo el anterior;
  - un proyecto recién creado podía dar 403 al creador si ese id ya se había pedido antes de existir.
- **Arreglo, con autorización del usuario:** `ProyectoMembresiaCache.invalidar(proyectoId, usuarioId)`, llamado en `ProyectoService.crear` (creador y miembros iniciales), `agregarMiembro`, `cambiarRolMiembro`, `eliminarMiembro` e `InvitacionService.aceptar`.
  - Descarta la entrada al momento y otra vez en `afterCommit`: una petición concurrente que llegue antes del commit todavía lee la fila vieja y la vuelve a cachear.
  - No se invalida al borrar un proyecto: con el proyecto borrado el servicio responde 404 igual, y los ids no se reutilizan.
- **Tests:** `ProyectoMembresiaCacheInvalidacionTest`, 4 tests (aceptar invitación, agregar miembro, quitar miembro, cambiar rol en las dos direcciones).
  - Cada uno consulta antes con el permiso viejo para dejarlo cacheado; sin eso pasarían aunque no se invalidara nada.
  - **Comprobado que detectan el bug:** con `invalidar` desactivado fallan los 4.
  - **Suite completa: 230 tests, 0 fallos.**
- **Verificación en vivo** con el frontend: invitación pendiente → aviso → diálogo → aceptar → detalle del proyecto sin 403.

### Sesión 16 de septiembre — el MPA se bloquea al preparar, no al subir (hecho desde la sesión del frontend)

Pedido del usuario: por error humano se puede subir el documento equivocado, y `POST /mpa/final` bloqueaba el MPA en el mismo paso. Ahora el bloqueo llega al marcar la sub-fase como preparada, y el frontend lo confirma antes nombrando los archivos que se entregan.

- **Hallazgo:** `mpa.bloqueado` no impedía nada. Era solo una marca: se podía seguir subiendo y borrando versiones finales con el MPA "bloqueado". Lo único que frenaba cambios era `validarNoAprobada`.
- **`MpaService`:**
  - `obtenerEstado` deriva el bloqueo de la fase: `true` con `PREPARADO` o `APROBADO`, y `fechaBloqueo = preparadoEn`.
  - `subirFinal` solo delega en `EvidenciaService.subir` y devuelve el estado.
  - La observación del revisor desbloquea sola, sin código aparte.
- **`EvidenciaService.validarMpaNoBloqueado`:** con contexto `MPA_FINAL` y fase `PREPARADO`, lanza `MpaBloqueadoException` (409, "MPA bloqueado").
  - Se llama en los dos `subir` y en `eliminar`, así que rige también por `/evidencias`.
  - `APROBADO` sigue cubierto por `validarNoAprobada`.
  - No alcanza a otros contextos ni a otras sub-fases.
- **Borrados** `Mpa.java` y `MpaRepository.java`, que quedaron sin uso. La tabla sigue en la base; anotado en deuda técnica.
- **Tests** en `MpaControllerTest`: 5 nuevos en lugar de `subirFinalMarcaBloqueado`.
  - `subirFinalNoBloqueaYSePuedeCorregir`: sube, borra y vuelve a subir.
  - `prepararBloqueaLaVersionFinal`: 409 por `/mpa/final`, por `/evidencias` y al borrar.
  - `observarDesbloqueaElMpa`.
  - `aprobadaSigueBloqueado`.
  - `elBloqueoNoAlcanzaAOtrasEvidencias`.
  - **Suite completa: 234 tests, 0 fallos.**
- **Verificación en vivo** con el frontend:
  - subir no bloquea;
  - la confirmación nombra el archivo;
  - "Cancelar" no prepara;
  - preparar bloquea (409 por API);
  - observar desbloquea.

### Sesión 16 de septiembre — bloqueo optimista en 4.1, 4.2 y 4.3 (hecho desde la sesión del frontend)

A pedido del usuario. Materialidad, la configuración del muestreo y los riesgos tenían `@Version` sobre `actualizado_en`, pero sus DTO no llevaban `version`: dos personas con el formulario abierto se pisaban sin aviso, y el 409 solo aparecía si las escrituras coincidían en vuelo.

- **Contrato**, igual que en `EntornoExternoService`:
  - `OffsetDateTime version` al final de `MaterialidadRequest`, `MaterialidadResponse`, `MuestreoConfiguracionRequest`, `MuestreoConfiguracionResponse`, `RiesgoRequest` y `RiesgoResponse`;
  - si llega y no coincide con `actualizadoEn` → `OptimisticLockingFailureException` → 409 "Conflicto de edición", antes de escribir nada;
  - `null` no compara, así que los clientes viejos siguen funcionando.
- **`saveAndFlush` + `entityManager.refresh`** en `MaterialidadService.actualizar`, `MuestreoService.actualizarConfiguracion` y `RiesgoService.crear/actualizar`. Postgres redondea `actualizado_en` a microsegundos, y sin releer la versión devuelta no coincidiría con la guardada.
- **En el riesgo, la versión solo cuenta al editar**; al crear se ignora.
- **En muestreo, la fila también cambia al subir población y al ejecutar.** Que otra persona haga cualquiera de las dos cuenta como conflicto para quien configura, a propósito.
- **Voseo corregido:** "Ejecutá el muestreo antes de confirmarlo" → "Ejecuta…".
- **Tests:** uno por módulo:
  - `versionDesactualizadaDaConflictoYNoAlteraLosDatos`;
  - `editarConVersionDesactualizadaDaConflictoYNoAlteraElRiesgo`;
  - `configuracionConVersionDesactualizadaDaConflictoYNoAlteraLosDatos`.

  Cada uno comprueba que con la versión devuelta se guarda, que con una vieja da 409 y que los datos no cambian. **Suite completa: 237 tests, 0 fallos.**
- **Verificación en vivo** con el frontend: en las tres pantallas, la escritura de la otra persona queda intacta y aparece el aviso de conflicto.

### Sesión 16 de septiembre — progreso de fases en el listado de proyectos (hecho desde la sesión del frontend)

Pedido del usuario: un porcentaje de progreso total en `/proyectos`. Sin datos en el listado, el frontend habría tenido que pedir el índice de fases de cada proyecto de la página (10 peticiones más).

- **`ProyectoListItemResponse`** suma `fasesTotal`, `fasesAprobadas` y `fasesIniciadas` (`estado != null`, aprobadas incluidas). Son conteos crudos a propósito: el frontend decide que el porcentaje cuenta aprobadas.
  - `desde(Proyecto)` pasó a `desde(Proyecto, ProgresoFases)`; un `null` da ceros.
- **`FaseRepository.contarProgreso`**: un `SELECT new ProgresoFases(...)` con `COUNT` y `SUM(CASE …)` agrupado por proyecto, sobre los ids de la página.
  - `progresoPorProyecto` lo devuelve como mapa y evita la consulta si no hay ids.
  - Lo usan `ProyectoService.listar` y `DashboardService.obtener`, así que `proyectosRecientes` también lo trae.
- **Test:** `listadoYPanelTraenElProgresoDeFases` (1.1 aprobada y 1.2 preparada → 11 / 1 / 2 en el listado y en el panel). **Suite completa: 238 tests, 0 fallos.**

### Sesión 17 de septiembre — modelo de riesgo de auditoría en la 4.3 (hecho desde la sesión del frontend)

El usuario preguntó si el análisis de riesgos contempla riesgo inherente, de control y de detección. **No lo hacía**: esos términos no aparecían en ningún archivo de los dos repos, y el único campo con vocabulario de auditoría (`muestreo.riesgo_incorreccion_material`) se elegía a mano y no entraba en ningún cálculo.

- **Diseño elegido con el usuario:** el mapa de calor **es** el riesgo inherente. La NIA 315 lo valora por verosimilitud y magnitud, que es lo que `impacto × probabilidad` ya pedía, así que no se pregunta dos veces y la pantalla queda con una sola escala.
- **Migración `V19__riesgo_control_deteccion.sql`:** `riesgo_control` y `riesgo_deteccion`, `VARCHAR(20)` nullables con `CHECK IN ('ALTO','MODERADO','BAJO')`. El inherente y el de incorrección material **no se guardan**.
- **`ModeloRiesgoAuditoria`** (clase pura, sin Spring): `inherenteDe(puntuacion)`, `incorreccionMaterial(inherente, control)` con la tabla 3×3 escrita entera, y `deteccionSugerida(rim)` como inverso.
  - La matriz es **simétrica** (inherente y control pesan igual) y **prudente**: un control fuerte sobre un inherente alto baja un escalón, no dos — el control no elimina el riesgo inherente (NIA 315) y un riesgo significativo exige respuesta sustantiva igual (NIA 330).
- **`NivelRiesgo`** es un enum nuevo del módulo riesgo, no el de muestreo: son campos distintos y compartirlo haría que riesgo dependa de muestreo.
- **DTOs:** `RiesgoRequest` recibe los dos campos guardados; `RiesgoResponse` devuelve además `riesgoInherente` y `riesgoIncorreccionMaterial` derivados, para que ningún cliente repita la regla.
- **MPA, sección 6:** una columna más ("RI / RC → RIM (RD)") y un párrafo de leyenda antes de la tabla, porque el `.docx` se lee fuera del sistema. Seis columnas y no ocho: con más, la descripción queda ilegible en Word.
- **Tests:** `ModeloRiesgoAuditoriaTest` (7, incluida la simetría y el caso "Alto + Bajo = Moderado"), 5 nuevos en `RiesgoControllerTest` (derivación, riesgo sin valorar, recálculo al bajar el control, detección que se aparta de la sugerencia, nivel inválido → 400) y el del `.docx`. **Suite completa: 250 tests, 0 fallos.**
- **Del lado del frontend** (ver su `NEXT_STEPS.md`): el diálogo de la 4.3, una columna en la tabla, y el nivel más alto ofrecido al cuestionario de muestreo de la 4.2 con un botón, sin guardar nada solo.

### Sesión 19 de septiembre — marco regulatorio vs. marco normativo en la 1.1 (hecho desde la sesión del frontend)

La cátedra le pidió al usuario separar en dos el campo `marco_regulatorio_especifico` de la sub-fase 1.1. Mezclaba el entorno legal del **negocio** (quién regula a la entidad y qué le exige) con el marco técnico del **trabajo** (bajo qué normas se preparan y se auditan los estados financieros). El concepto de "marco normativo" no existía en ningún archivo de los dos repos.

- **Migración `V20__entorno_externo_marcos_y_objetivos.sql`:** `RENAME COLUMN marco_regulatorio_especifico TO marco_regulatorio`, más `marco_normativo` y `objetivos_estrategias` (`TEXT` nullables). Los dos marcos llevan `COMMENT ON COLUMN`: en castellano "regulatorio" y "normativo" se leen casi como sinónimos y esa ambigüedad **es** el motivo del cambio; además `sad_ucb_postgresql.sql` sigue congelado en V8, así que la base viva es la única referencia actualizada del esquema.
- **Verificado contra la base de Docker Compose:** las 14 filas de `entorno_externo` conservaron su texto tras el rename. Una de ellas tenía `"NIIF para Pymes"` en el campo regulatorio — o sea, el problema que la cátedra señaló, ya presente en los datos.
- **`EntornoExternoRequest`/`Response`** suman los tres componentes. Van contiguos y son los dos `String`: invertirlos compila sin advertencia, así que el test nuevo (`guardaLosDosMarcosYLosObjetivosPorSeparado`) usa valores distintos y reconocibles, y comprueba sobre el PUT **y** sobre un GET posterior (son dos mapeos distintos).
- **`MpaBorradorGenerator`:** `seccionesSugeridas()` se partió en `origenYMetodologia` (8 y 9), `normasAplicables` (10, que ahora recibe datos) y `honorariosYFacturacion` (11), para no tocar la numeración. Las etiquetas del numeral 10 explican la diferencia entre los dos marcos dentro del propio documento, por el mismo criterio que la leyenda de siglas de la sección 6: el `.docx` lo lee un docente sin los textos de ayuda del formulario a mano.
- **`MpaControllerTest`** deja de sembrar "NIA" en el campo regulatorio y fija la decisión de diseño con asserts de posición (el texto del marco aparece **después** del título del numeral 10, o sea no quedó en el numeral 1) y de no duplicación.
- **Suite completa: 251 tests, 0 fallos.**
- **Pendiente de otra máquina:** `docs/tesis/uml/clases_3_fases_conocimiento.puml` y `resumen_clases_2.puml` ya tienen los atributos nuevos, pero acá no hay `plantuml.jar` para regenerar las imágenes de `docs/tesis/build/`. Al regenerarlas, **mirar** la del resumen: esa vista está pensada para entrar alta y angosta en una página vertical y `EntornoExterno` creció dos líneas.
- **Del lado del frontend** (ver su `NEXT_STEPS.md`): los cinco campos de la 1.1 con ayuda persistente, "Estructura de propiedad y gobierno" en la 1.2, "Referencia normativa" en la 4.3 y el ensayo E2E, al que se le cerró un agujero que lo dejaba en verde con la corrección perdida.
- **Commiteado** en `f902afd`; el frontend, en `9817103`. Ensayo E2E contra el backend real: 110/110.

Al cierre de la sesión se analizó, a pedido del usuario, si el administrador debería poder repartir su propio rol. Salió el plan del administrador descrito arriba en "Estado actual" — **aprobado y sin empezar**. La pregunta puntual se resolvió así: **un administrador sí puede delegar el rol y suspender a otro administrador**, como en ISO/IEC 27001 A.8.2 y NIST SP 800-53 AC-2/AC-6, y como hacen Google Workspace, Entra, AWS IAM y GitHub — ninguno construye jerarquías de administradores; todos exigen controles alrededor del privilegio. Acá los que ya existen (acción reversible con `activo = false`, protección del último administrador activo, `AdminBootstrapRunner` como rescate) se completan con el registro en la bitácora y el aviso a los demás administradores.

### Sesión 20 de septiembre — el administrador del sistema (hecho desde la sesión del frontend)

Salió de una pregunta del usuario: si el administrador que se crea tras el despliegue debería poder darle su propio rol a otros, o si convenía un único administrador que delegue un rol menor. Revisando el código apareció algo más de fondo, y el trabajo terminó siendo otro.

**Lo que se encontró.** El rol mezclaba dos poderes que en auditoría no van juntos: administrar el sistema (usuarios, diccionario) y operar sobre el trabajo de auditoría. `ProyectoSecurity` le concedía `esMiembro`/`esRevisor`/`esOperativo` en cualquier proyecto sin ser miembro, así que podía firmar el ciclo completo él solo. Y ninguna acción sobre usuarios dejaba rastro: `auditoria_log` existía desde el primer sprint, la escribían cuatro acciones de fase y proyecto, y **no había endpoint para leerla**.

**La respuesta a la pregunta original:** permitir la administración entre pares, que es lo que hacen las normas y la industria, y agregarle los controles que faltaban. Detalle y motivo en la tabla de decisiones.

- **`V21`**: el `CHECK` de `V1` no admite el valor nuevo, así que hay que soltarlo antes del `UPDATE` y recrearlo después. Se recreó con nombre explícito (`chk_usuario_rol_sistema`) en vez del generado por Postgres.
- **`ProyectoSecurity`** documenta la regla donde vive, incluido el caso de borde: fuera de una petición HTTP (una tarea programada futura) no hay verbo que mirar y **no** se concede el pase.
- **Un test existente se cayó, y era correcto que se cayera:** `noSePuedeRomperElBalanceMinimoDeRoles` degradaba al único revisor usando la cuenta de administración. Ese camino ya no es alcanzable por HTTP —cambiar roles exige ser revisor del proyecto, y con un solo revisor el único que podría hacerlo es él mismo, que está bloqueado aparte—, así que el guard de balance quedó como defensa en profundidad y se prueba en su propio nivel, llamando al servicio.
- **Un defecto encontrado verificando en el navegador, no en los tests:** `GET /auditoria` paginaba sin `ORDER BY`, así que la primera página traía lo más **antiguo**. Con 293 filas, lo que acababa de pasar estaba en la última página. Se corrigió con un orden por defecto (`id` descendente, no `creado_en`: dos acciones de la misma transacción comparten el instante y el desempate quedaría al azar) y se fijó con un test.
- **Suite: 260 tests, 0 fallos.** El ensayo E2E del frontend siguió en 110/110 sin tocar nada: ningún paso dependía del pase de escritura.
- **Pendiente de otra máquina:** acá no hay `plantuml.jar` ni el módulo `python-docx`, así que los diagramas y el documento de la tesis no se pueden regenerar. Los datos de `docs/tesis/` ya están actualizados (actor renombrado, caso de uso nuevo `consultar-bitacora`, enum `RolSistema` en los dos `.puml`) e importan sin error.

**Ampliación del mismo día — filtros de la bitácora.** A pedido del usuario, después de confirmar que la bitácora muestra lo de **todos** los usuarios y no solo lo de los administradores: se agregaron el recorte por autor (`q`) y el filtro `soloAdministradores`, con sus dos tests (uno de ellos fija explícitamente la limitación del rol actual, ascendiendo a alguien y comprobando que su acción anterior pasa a entrar en el filtro). **263 tests, 0 fallos.**

---

## Sesión 20 de septiembre de 2026 (segunda parte) — restablecer la contraseña de un usuario

A pedido del usuario, porque el sistema no manda correos y por lo tanto no puede existir un "olvidé
mi contraseña". Hasta acá **una contraseña perdida era una cuenta perdida**: la única salida era
crear otra cuenta, con lo que la persona perdía su historial y las fases seguían apuntando al
usuario viejo. Estaba previsto como hueco — `HANDOFF.md` decía textualmente *"para eso no hay
endpoint todavía"*.

**Decisión de fondo, consultada antes de empezar: la contraseña generada es _temporal_.** Quien la
recibe entra con ella y lo primero y único que puede hacer es definir una propia. Sin ese paso, el
administrador quedaría conociendo indefinidamente una credencial válida de otra persona, lo que
vacía la autoría que `fase.preparado_por` / `revisado_por` existen para probar. Es lo que pide NIST
SP 800-63B para un secreto generado por el sistema y entregado por un tercero.

**Qué entró.** Migración `V22` (`usuario.password_temporal`, `DEFAULT FALSE` para no encerrar a
nadie por una migración), `GeneradorPasswordTemporal`, `POST /usuarios/{id}/resetear-password`,
`PasswordTemporalFilter`, y dos acciones nuevas de bitácora (`USUARIO_PASSWORD_RESETEADO` y
`USUARIO_PASSWORD_DEFINIDA`). El detalle y los porqués están en `HANDOFF.md` §10, nota del
2026-09-20; acá van solo las cosas que no se deducen del código.

- **`AuthService` ganó una dependencia de `AuditoriaService`, que no tenía.** `cambiarPassword` no
  registraba nada, y sin la contraparte la bitácora contaría que a alguien le restablecieron la
  contraseña y **nunca** que la definió: el incidente quedaría abierto en el registro. A.8.16 pide
  monitorear la secuencia, no un extremo.
- **`AdminBootstrapRunner` fuerza `passwordTemporal = false` al rescatar.** Sin esa línea, rescatar
  una cuenta que había sido restablecida la deja entrando y chocando contra el candado, justo
  cuando ya no queda nadie que pueda destrabarla. El rescate existe para ese momento.
- **El generador cumple `@PasswordSegura` por construcción, no por reintentos**: coloca a propósito
  una letra y un dígito y después baraja. Un bucle "genero y si no cumple repito" sería una garantía
  estadística donde se puede tener una estructural. Su test valida contra el **mismo**
  `PasswordSeguraValidator` que usa la API, así que si alguien endurece la política y se olvida del
  generador, el test avisa.

**Un defecto que atraparon los tests, y no era menor.** El filtro usaba `request.getServletPath()`,
que devuelve **cadena vacía** cuando el servlet está mapeado en la raíz — el caso de este proyecto.
La lista blanca no coincidía con nada, así que el candado bloqueaba también `GET /auth/me`,
`POST /auth/cambiar-password` y `POST /auth/logout`: el usuario quedaba encerrado **sin salida**, ni
siquiera para cerrar sesión. Se usa `getRequestURI()` menos el context path.

**Verificación. 283 tests, 0 fallos** (263 + 20: 9 de integración del endpoint, 6 del candado en
`AuthControllerTest`, 5 unitarios del generador). Dos cosas que ninguna suite cubre y se comprobaron
aparte:

- **El 403 sale con cabeceras de CORS.** El filtro escribe la respuesta por su cuenta, así que si
  quedara antes del filtro de CORS el navegador reportaría un error de CORS en vez del 403 y el
  frontend nunca vería el motivo. **Con `curl` no se detecta** — se verificó con `Origin` del
  frontend, y el preflight `OPTIONS` (que no lleva `Authorization`) pasa intacto con 200.
- **El ensayo E2E del frontend pasó de 110 a 123/123**, con el ciclo completo del restablecimiento:
  es lo único que ejercita el candado de punta a punta con HTTP real.

**Limitación asumida, anotada en el javadoc:** `Usuario` no tiene `@Version`, así que dos
administradores restableciendo a la misma persona a la vez dejan valer al último, y el primero se
queda con un papel con una contraseña que ya no sirve. Agregar bloqueo optimista a la entidad solo
por este caso sería desproporcionado.

**Fuera de alcance a propósito:** marcar como temporal también la contraseña que el administrador
inventa en `POST /usuarios` (una línea, cierra el mismo agujero, pero cambia el alta y no es lo que
se pidió), y el vencimiento de la contraseña temporal — sin correo, "venció" y "pedile otra al
administrador" son la misma cosa.

**Dos correcciones del 21 de septiembre, las dos señaladas por el usuario leyendo la pantalla.**

1. **Voseo en tres textos de cara al usuario.** El módulo nació con *"vas a tener que comunicársela
   vos"* en el diálogo de confirmación del frontend, *"por acá"* en el 409 de cuenta propia y *"vas
   a tener que"* en el aviso al afectado. La convención del proyecto es español neutro, tuteo,
   nunca voseo (§15 de `HANDOFF.md`) — y esa nota ya advertía que **no hay test ni lint que lo
   atrape**. Se cumplió la advertencia: no lo cazó nada automático. Quedó anotado ahí que la
   convención se sostiene solo con revisión deliberada al cerrar cada módulo, y que los mensajes de
   `NotificacionService` son los más fáciles de olvidar porque no son errores.

2. **El aviso al afectado pedía algo ya hecho.** Decía *"La próxima vez que entres tendrás que
   definir una nueva"*, y es **imposible de leer antes de haberlo hecho**: con la marca puesta,
   `GET /notificaciones` cae en el 403 del filtro, y la única pantalla a la que el frontend deja
   llegar no tiene campana. Para cuando alguien abre su bandeja ya definió la suya, así que la
   instrucción en futuro sonaba a pendiente inexistente. Ahora dice *"X restableció tu contraseña.
   Si no lo pediste, avisa a un administrador"* — un hecho más una salida, que es para lo que el
   aviso existe realmente: no guiar a nadie (de eso ya se encarga el candado, por la fuerza) sino
   ser el hilo del que tirar ante un restablecimiento que nadie pidió. El test lo fija en las tres
   direcciones: que nombre el hecho, que dé la salida y que **no** diga "tendrás que" ni "próxima
   vez". El porqué quedó en `HANDOFF.md` §10, porque es de las cosas que alguien deshace sin querer
   al "mejorar" un texto.

**Señalado y no hecho:** la pantalla de definir contraseña dice *"Un administrador restableció tu
contraseña"*, en genérico. Nombrar **quién** sería el primer momento en que alguien podría notar
algo raro —antes que la notificación—, pero pide exponer en `/auth/me` quién hizo el último
restablecimiento, y eso hoy no está. Queda como opción, no como supuesto.

---

## Sesión 21 de septiembre de 2026 — dos deudas técnicas, y una tercera que no estaba anotada

A pedido del usuario, tras repasar el registro de deuda. De las dos que se atacaron, **una ya estaba
resuelta** y la otra resultó más chica de lo anotado; lo que sí apareció fue un defecto silencioso
que nadie había visto.

### El logout no cerraba la sesión (la única deuda 🔴)

Revocaba solo el access token; el refresh seguía canjeable siete días. El detalle, el porqué del
enfoque y los casos borde están en `HANDOFF.md` §10, nota del 2026-09-21. Lo que vale recordar acá:

- **Se resolvió sin cambiar el contrato ni la base**, grabando dentro del access token cuál es su
  refresh (claims `rjti`/`rexp`). La pieza que lo hizo posible ya existía y estaba sin usar:
  `TokenGenerado` devuelve el `jti` desde siempre, y `emitirPar` lo tiraba.
- **Sobrevivió tanto porque había un test verde que miraba la mitad correcta.**
  `logoutRevocaElAccessToken` comprobaba justamente lo único que sí funcionaba. Es el mejor ejemplo
  que tenemos de que la cobertura no es lo mismo que la garantía.

### Los 500 que debían ser 400 — y el defecto que escondían

- **`@Size` faltante:** al ir a cubrir "todos los DTO con columnas `VARCHAR`" resultó que muestreo,
  materialidad y riesgo **ya los tenían**, coincidiendo con el DDL. Lo único que faltaba eran los
  cinco campos de los tres records anidados.
- **El hallazgo serio, que no estaba en ninguna lista:** las tres listas de las fases 1 y 2
  (`competidores`, `equipo`, `sucursales`) se declaraban **sin `@Valid`**, y Bean Validation no baja
  a los records anidados sin esa cascada. O sea que los `@NotBlank` que esos records tienen **desde
  el baseline nunca se estaban evaluando**: se podía guardar un competidor sin nombre. Los tests se
  escribieron antes del arreglo para verlos fallar, y los tres modos de falla quedaron registrados:
  **200** (la regla muerta), **500** (la deuda anotada) y **200** (sin tope en los `TEXT`).
- **Tope de 5000 en los campos `TEXT`**, por decisión del usuario. No evita ningún 500 —Postgres
  acepta lo que le manden— sino que cierra el hueco de mandar megabytes salteándose la interfaz.
  Vive en `common/Limites.java`, que es el primer lugar del backend donde un largo compartido se
  puede auditar de un vistazo; los de columna siguen como literal al lado de su campo.
- **El enum del muestreo ya estaba arreglado.** El reporte era del 2026-09-09 y el handler de
  `HttpMessageNotReadableException` entró el 2026-09-11. Solo faltaba el test que lo fijara para ese
  endpoint; la deuda llevaba dos semanas anotada de más.

**Es la segunda vez en dos días que una deuda anotada resulta estar resuelta** (la anterior fue
`estructura_propiedad`, que figuraba a la vez como hecha y como pendiente). Vale revisar el resto de
la lista contra el código antes de estimar trabajo a partir de ella.

**Verificación: 293 tests, 0 fallos** (263 al empezar el día). El ensayo del frontend pasó de 123 a
**124/124**: la línea del refresh token tras el logout era una nota informativa desde el 2026-09-16
y ahora es una comprobación.

**Adenda del mismo día — el idioma de los mensajes de validación.** Salió de preguntarse si quedaba
algo *roto* en el código, no pendiente. Sí quedaba, y era consecuencia directa de lo de recién: al
convertir varios 500 en 400, esos mensajes de Bean Validation pasaron a verse mucho más, y su idioma
**dependía del navegador de quien llamara** (`Accept-Language`), con el idioma de la JVM como
respaldo. Comprobado contra el backend corriendo: el mismo `PUT` devolvía *"el tamaño debe estar
entre 0 y 200"* sin el header y *"size must be between 0 and 200"* con `Accept-Language: en-US`.

Lo que lo hace interesante como caso: **en una máquina de desarrollo configurada en español no se
ve**. El respaldo era el idioma correcto por casualidad. En Cloud Run, que arranca en inglés, habría
salido en inglés siempre y para todos — un defecto que solo aparece al desplegar. Y la deuda estaba
anotada con el diagnóstico equivocado ("salen en inglés"), que habría llevado a traducir a mano
mensajes que ya venían traducidos.

Corregido en `config/ValidacionConfig.java` con un `MessageInterpolator` que ignora el locale del
pedido. **294 tests.**

---

## Sesión 21 de septiembre de 2026 (tercera parte) — las tres deudas restantes

A pedido del usuario, tras confirmar que solo quedaban tres arreglos de código reales (el resto era
decisión de producto o estaba bloqueado desde afuera): la purga de `token_revocado`, la tabla `mpa`
sin uso, y (del lado del frontend) que 4.2 perdiera la configuración al cambiar de paso.

- **`PurgaTokensRevocados`** — `@Scheduled`, cron diario de madrugada (`SAD_UCB_TOKENS_PURGA_CRON`),
  borrado masivo de las filas ya vencidas. Verificado contra la base de desarrollo real: 50 filas
  esperando. Tres tests, y el que más importa es el que confirma que **no** toca una revocación
  vigente — borrar de más ahí le devolvería validez a un token que alguien cerró.
- **Tabla `mpa` borrada** (`V23__eliminar_tabla_mpa.sql`). Antes de tocarla: confirmado que ninguna
  clase la mapea (`@Table("mpa")` no aparece en ningún lado) y que sus 6 filas no traían nada que
  `fase.estado` no reconstruya — 4 tenían `estado = NULL`, dato válido del dominio, no huérfano.
  Verificado contra la base real y no solo Testcontainers: Flyway aplicó la V23, la tabla desapareció
  y el backend arrancó sano.

**Verificación: 297 tests, 0 fallos.** Frontend **570** (el arreglo de `MuestreoPanel` está de su
lado). El ensayo contra el backend real: **124/124**, con la base ya en V23.

Con esto, la lista de deuda técnica del backend queda en lo bloqueado desde afuera (GCP, Gemini, el
servicio de IA) y en lo que es decisión de producto, no código (la enumeración de correos) o
requisito de tesis pendiente de sprint propio (las pruebas unitarias puras).

---

## Sesión 22 de septiembre de 2026 — Swagger apagado fuera de dev

A pregunta del usuario: *"¿esos links no deberían estar protegidos?"*. Hasta hoy no había ninguna
configuración de springdoc, así que Swagger UI y `/v3/api-docs` quedaban activos en **cualquier**
entorno, incluido un despliegue real.

No abrían ningún endpoint —cada uno sigue exigiendo su JWT y su rol—, pero le entregaban a cualquiera
el mapa completo de la API: cada ruta, cada parámetro, qué es público y qué no. Ahora están apagados en
`application.yaml` y encendidos solo en `application-dev.yaml`, el mismo criterio que ya seguían la base
de datos y el administrador de arranque. Se pueden encender a propósito en otro entorno con
`SPRINGDOC_API_DOCS_ENABLED` / `SPRINGDOC_SWAGGER_UI_ENABLED`.

`ErroresDeSpringMvcTest.laDocumentacionDeLaApiNoSeExponeFueraDeDev` lo fija. Funciona porque los tests
corren **sin** el perfil dev, así que ven la configuración de producción. Se comprobó que el test es
real: con la configuración vieja falla (200 en vez de 404). Y en dev, las dos rutas siguen respondiendo
200. **298 tests.**

---

### 2026-09-22 — Descripción opcional en las evidencias, y 1.2 sin bloque propio de análisis de riesgo

Pedido del usuario: en 1.2 aparecían **dos zonas de subida**, y una se llamaba "Análisis de riesgo",
igual que la de 4.3. Se dejó solo la de documentos de respaldo, y a **todos** los archivos se les
puede poner una descripción opcional que diga qué son.

- **`V24__evidencia_descripcion.sql`**: `evidencia.descripcion VARCHAR(500)` y un `UPDATE` que pasa a
  `'otro'` los `'analisis_riesgo'` de la fase 1.2. Sin ese `UPDATE`, esos archivos quedaban
  invisibles: la pantalla ya no los pide. Aplicada contra la base de desarrollo: los **11** de 1.2
  pasaron a `'otro'`; los 11 de 4.3 no se tocaron.
- **Un defecto que se arregló de paso.** El anexo "Mapa de calor de riesgos" del borrador del MPA
  lista **todo** `'analisis_riesgo'` del proyecto, sin filtrar por fase, así que los análisis de
  riesgo de 1.2 aparecían ahí como si fueran mapas de calor. Con la migración ya no hay de esos en
  1.2, y el anexo queda con lo de 4.3. No hizo falta tocar `MpaBorradorService`.
- **`POST /evidencias`** acepta `descripcion` (opcional). Se recorta; en blanco se guarda `null`.
  Pasarse de 500 da **400** `"Error de validación"` con `detail` `"descripcion: ..."`, con el mismo
  formato que el resto de los errores de validación, y sin dejar el archivo guardado a medias. Va
  en una excepción propia (`DescripcionDemasiadoLargaException`) y no en `ArchivoInvalidoException`,
  porque el archivo está bien: lo que falla es un campo. `EvidenciaResponse` trae `descripcion`.
- Solo se escribe al subir: **no hay endpoint para editarla después**. Si hace falta, sería un
  `PATCH /evidencias/{id}`.
- `'analisis_riesgo'` **sigue siendo válido** para cualquier fase por API (el `CHECK` no cambió); lo
  que cambió es que el frontend ya no lo ofrece en 1.2.

3 tests nuevos en `EvidenciaControllerTest` (se guarda y aparece en el listado; en blanco da `null`;
500 entra y 501 da 400). **301 tests.**

---

### 2026-09-22 — Retirar una sub-fase de revisión

Pedido del usuario: quien marca una sub-fase como preparada por error no tenía cómo deshacerlo.
Dependía de que un revisor la observara, lo que exige un comentario y deja en el historial una
revisión que no fue tal.

- **`POST /fases/{id}/retirar`**, solo operativos (`esOperativoDeFase`), solo desde `PREPARADO`. Desde
  cualquier otro estado da 409, incluido `APROBADO`: la aprobación sigue siendo terminal, y esto no
  es una forma de desaprobar.
- **A qué estado vuelve.** `OBSERVADO` si venía de una observación, con el comentario a la vista, y
  `NULL` si no. Se deriva de `comentario_observacion` y no del historial: preparar nunca lo borra,
  observar siempre lo escribe, y solo aprobar (terminal) lo limpia. Funciona también con datos
  sembrados sin historial. `preparado_por` y `preparado_en` se limpian, porque ya no está preparada;
  quién la preparó sigue en el historial.
- **`V25__fase_historial_retirada.sql`**:
  - `estado_nuevo` pasa a admitir `NULL`, porque sin eso no se podía registrar la vuelta a "Por
    iniciar".
  - Nueva columna `retirada BOOLEAN NOT NULL DEFAULT false`. Retirar una sub-fase observada escribe
    `PREPARADO → OBSERVADO`, la misma fila que un revisor al observar, y la marca es lo que las
    distingue.
  - `FaseHistorialResponse` trae `retirada`.
  - Aplicada contra la base de desarrollo.
- **Bitácora** `FASE_RETIRADA`, y **aviso a los revisores**: al prepararla les llegó "espera tu
  revisión", y sin el aviso la abrirían y la encontrarían editable. El estado del proyecto se
  recalcula igual que en las otras transiciones. En 5.2, retirarla desbloquea la versión final del
  MPA, igual que observarla.
- Si un revisor aprueba u observa al mismo tiempo, pasa solo la primera: la otra encuentra un estado
  que ya no es `PREPARADO` y recibe 409.

6 tests nuevos en `FaseControllerTest`:
- vuelve a "Por iniciar" y el proyecto deja de estar en revisión;
- vuelve a observada con su comentario;
- el historial distingue el retiro y queda en la bitácora;
- un revisor recibe 403;
- da 409 desde "Por iniciar" y desde aprobada;
- avisa a los revisores y se puede volver a preparar.

**307 tests.**

---

### 2026-09-22 — Objetivos específicos como lista

Pedido del usuario: "objetivos específicos" se llenaba en un área de texto libre, y cada persona lo
escribía a su manera. En la base de desarrollo, solo 2 de los 15 proyectos con el campo lleno lo
habían escrito como lista; el resto, en una sola línea. El borrador del MPA lo copiaba en un
párrafo, así que una lista escrita a mano salía pegada.

**Se decidió no cambiar el esquema.** La columna sigue siendo un solo `TEXT`, ahora con un objetivo
por línea. No hay migración, y el contrato de la API no cambió. Se descartó una tabla propia
(como `equipo_encargo`) porque nada del sistema consulta un objetivo por separado. Si algún día hace
falta (por ejemplo, enlazar cada objetivo con un riesgo), partir este texto sería la migración.

- **`alcance/service/ObjetivosEspecificos.partir`**: parte por línea y quita la numeración o viñeta
  escrita a mano ("1. ", "2) ", "- ", "• "), **solo si la sigue un espacio**, para que "1.5 % de
  materialidad" no pierda su número. No parte por comas: "CxC, inventarios" es un objetivo. La misma
  regla está en `src/lib/objetivos.ts` del frontend, con los mismos casos en sus tests.
- **Borrador del MPA**: "Objetivos específicos:" y debajo cada uno en su renglón, numerado y con
  sangría. Sin objetivos, sigue el placeholder "(pendiente)".

`ObjetivosEspecificosTest` (6, unitarios puros), y `MpaControllerTest` manda los objetivos ya
numerados a mano y comprueba que salen uno por renglón y sin numeración doble. **313 tests.**

---

### 2026-09-22 — Elegir la hoja del Excel de población

El usuario preguntó si la importación de 4.2 dejaba elegir la hoja cuando el Excel tiene varias.
**No lo hacía:** `PoblacionExcelParser` leía siempre `getSheetAt(0)`, tanto en la vista previa como
en la importación. Con una carátula o un resumen como primera hoja, la vista previa mostraba eso y
nada avisaba que había otras hojas. Si se seguía adelante, se importaban filas equivocadas.

- **La vista previa** devuelve `hojas: [{indice, nombre}]`, solo con las **visibles**, y la `hoja`
  previsualizada. `indice` es la posición real en el libro, contando las ocultas, así que no hay
  ambigüedad si hay una oculta en medio.
- **`hoja` es opcional** en `POST /poblacion/vista-previa` y en `POST /poblacion`. Sin ella se usa
  la primera hoja **visible**. Antes se usaba la número 0 aunque estuviera oculta; eso se corrigió
  de paso. Una hoja inexistente, u oculta, da 400 con el motivo, porque la vista previa no la
  ofrece, así que pedirla es un error del cliente.
- Las ocultas y las "muy ocultas" (las que solo se muestran desde VBA) no se ofrecen: suelen ser
  tablas auxiliares.

4 tests nuevos en `MuestreoControllerTest`, sobre un libro con carátula, una hoja oculta y la
población en la tercera:
- la vista previa lista solo las visibles, con su índice real;
- se previsualiza e importa la hoja elegida;
- una hoja oculta o inexistente da 400 sin importar nada;
- sin elegir, se usa la primera visible aunque haya una oculta delante.

El test viejo de la vista previa también comprueba ahora `hojas` y `hoja`. **317 tests.**

---

### 2026-09-22 — La importación de población, contra una planilla real (BEBA)

El usuario probó la práctica "Selección de la muestra BEBA" y la importación se cortaba en la fila 73.
Al revisar el archivo aparecieron tres casos, cada uno de los cuales cortaba la importación entera,
y un defecto silencioso.

- **Cliente sin saldo** (Comextro, fila 73). Ahora **se omite y se informa** con su fila, su
  número de registro y el nombre del cliente (decisión del usuario, que prefirió omitirlo a
  importarlo con 0).
- **Fila de totales** (472: solo saldo, sin número, código ni cliente). Ahora se salta y se
  informa. La regla: una fila con saldo que no identifica a nadie no es un cliente. Si no se mapeó
  ninguna columna identificadora, no hay forma de reconocerla y se importa.
- **Saldo escrito como texto:** `‐  2.181,61` (fila 381), con guion blando, guion tipográfico,
  espacios y formato boliviano. Ahora lo lee **`MontoExcel`**:
  - Reconoce los dos formatos: el último separador que aparece es el decimal.
  - Un único separador seguido de 3 dígitos se toma como separador de miles.
  - Cualquier guion, al principio o al final, o los paréntesis, indican **negativo**. Por
    indicación del usuario, esos saldos se quedan en la población.
  - Quita espacios duros y el símbolo de moneda.
- **El defecto silencioso.** El texto se leía quitando las comas, como si estuviera en formato
  estadounidense, así que `2.181,61` quedaba en **2,18 sin ningún error**. En la planilla de BEBA no
  llegaba a pasar solo porque los guiones hacían fallar la lectura antes.
- **De paso:**
  - Las celdas con **fórmula** se leen por el resultado que Excel dejó guardado; antes se leía el
    texto de la fórmula.
  - `colNumeroFila`, `colCodigo` y `colCliente` son **opcionales**. Sin número de registro se usa
    la fila del Excel.
  - El código y el cliente se validan contra su columna (50 y 200 caracteres), con un 400 que
    indica la fila. Antes, pasarse daba un 500 al insertar.
- **`PoblacionResumenResponse`** suma `omitidasSinSaldo`, `filasNoDatos`, `saldosNegativos` y
  `saldosEnCero`. Negativos y ceros se importan y suman al total, pero **no entran a la muestra**:
  `ejecutar` también los descarta de las partidas específicas. En cuentas por cobrar son saldos
  acreedores, que se revisan aparte.

**Verificado con el archivo real**, en un proyecto temporal que después se borró:
- 462 clientes importados (463 menos Comextro), la fila 472 saltada y 4 negativos;
- el registro 374 quedó en −2.181,61;
- el total, **1.594.858,84**, coincide al centavo con una suma independiente hecha directamente
  sobre el archivo.

**Ojo con la práctica:** la fila de totales del Excel dice 4.009.500,29, y es el "valor monetario de
la población" que usa el ejercicio. No es una fórmula y **no coincide con la lista**, que suma
1.594.858,84. Si en la configuración se ingresa 4.009.500,29, con el intervalo de la práctica
(655.308,61) salen 7 posiciones, pero solo unas 3 caen dentro de la población real: las demás no
seleccionan a nadie.

Tests:
- `MontoExcelTest`: 8, unitarios puros.
- `MuestreoControllerTest`: 3 nuevos. Uno arma una planilla con los casos de BEBA más una
  fórmula; otro prueba las columnas opcionales; el tercero, el cliente demasiado largo.

**328 tests.**

---

### 2026-09-22 — Factor de confianza: coma decimal, notas y el porcentaje por error

El usuario preguntó si para un 95 % había que escribir 95 o 0,95. **Ninguno de los dos: es 3**, el
factor de confiabilidad del MUM. Al revisarlo aparecieron dos problemas:

- **El factor se leía con `new BigDecimal(texto)`.** Así, "3,0" con coma decimal, o
  "2,31 (90 %)" —el formato que el propio código documentaba como habitual—, recién fallaban al
  ejecutar. Ahora **`FactorConfianza.interpretar`** toma el número del comienzo, con coma o punto.
- **Nada frenaba el porcentaje en vez del factor.** Con 95, el intervalo salía 30 veces más chico y
  la muestra absurda; con 0,95, la muestra salía tres veces más chica que con 3. Todo sin ningún
  error. Ahora el factor tiene que estar entre **1 y 10**, y si no, da un 400 que explica que es el
  factor y no el porcentaje, con la tabla de valores.
  - El mínimo en 1 deja afuera el 0,7 (50 % de confianza), un factor poco usado, a cambio de
    atrapar el 0,95. Si algún día hace falta, se baja en esa clase.

`FactorConfianzaTest` suma 4 tests unitarios puros. El test existente con "abc" sigue dando 400.
**332 tests.**

---

### 2026-09-22 — El muestreo, según la NIA 530

El usuario dijo que la forma de manejar el muestreo era confusa y pidió alinearla con la normativa
internacional, para tamaño de muestra y para selección. Lo era, y por una razón concreta: el
cuestionario mezclaba **dos muestreos distintos** con **cuatro campos de texto libre que no entraban
en ningún cálculo**. El único número que el backend usaba de verdad era el factor, y lo tecleaba el
auditor copiándolo de una tabla impresa.

> **Corrección del 2026-09-23 sobre esta nota.** Acá decía que el cuestionario "venía del mockup", y
> **era falso**: el usuario mostró su origen real, un papel de trabajo de la cátedra con diez filas
> pregunta/respuesta (finalidad de la prueba, riesgo de incorrección material, población, valor
> monetario, partidas específicas, reducción por pruebas de controles, reducción por otros
> procedimientos, factor de confianza, materialidad de ejecución, desviaciones esperadas). Los campos
> que se quitaron **no eran invención de nadie**. El argumento de fondo (el factor se deriva, el riesgo
> de control ya está dentro del riesgo de incorrección material) sigue en pie, pero hay que escribirlo
> como lo que es: una decisión de modelar en vez de transcribir, no la corrección de un error ajeno.
> Verificado el mismo día contra el caso de ese papel — ver la nota del 2026-09-23 al final.

**Qué se corrigió, campo por campo:**

- **El factor de confianza ya no se teclea.** Se deriva del riesgo con `-ln(riesgo de aceptación
  incorrecta)`, redondeado hacia arriba a dos decimales: eso reproduce **exactamente** la tabla de
  factores de confiabilidad publicada (1 % → 4,61; 5 % → 3,00; 10 % → 2,31; 50 % → 0,70), que es la
  que el auditor copiaba. Los nueve valores están pinchados uno por uno en
  `ModeloMuestreoMumTest.elFactorReproduceLaTablaPublicada`: si ese test se cae, el número que
  muestra la pantalla dejó de ser defendible. `FactorConfianza` (y su test) se eliminaron.
- **El riesgo de aceptación incorrecta sale del modelo de riesgo de auditoría**, `RA / (RIM × ROPS)`
  con RA = 5 %: el riesgo de incorrección material valorado en 4.3 (alto 100 %, moderado 60 %, bajo
  30 %) y si hay o no otros procedimientos sustantivos sobre la misma afirmación (100 % o 50 %). Son
  seis combinaciones, pinchadas en un test parametrizado.
- **`reduccionRiesgoPruebasControles` se fue: contaba dos veces el mismo alivio.** El riesgo de
  control ya está dentro del riesgo de incorrección material (inherente × control,
  `ModeloRiesgoAuditoria`). Preguntarlo de nuevo daba muestras más chicas de lo que la norma admite.
- **`desviacionesEsperadas` se fue: es de otro muestreo.** Una tasa de desviaciones pertenece al
  muestreo de **atributos**, que sirve para pruebas de controles; este módulo hace pruebas de
  detalle sobre saldos. No se usaba en ningún cálculo, y estar ahí sugería que sí. Si algún día se
  implementan pruebas de controles, es una tabla aparte, no un campo de esta.
- **`incorreccionEsperada` es nueva**, y entra ampliada por el **factor de expansión** (tabla del
  AICPA, escrita entera porque no tiene forma cerrada). Antes la fórmula solo servía para el caso de
  esperar cero errores. Si lo esperado, ampliado, llega a la materialidad de ejecución, se rechaza
  **al guardar** el cuestionario —no al ejecutarlo—, con un mensaje que dice qué hacer.
- **`valorMonetarioPoblacion` se fue, y este era un bug de verdad.** El auditor tecleaba a mano el
  valor de una población que el sistema ya había importado y sumado. Si los dos números no
  coincidían, el tamaño se calculaba sobre uno y la selección recorría el otro: con un valor
  tecleado mayor al real, la muestra salía **con menos elementos de los calculados** y nadie se
  enteraba. Ahora el valor sale de los elementos importados, separando lo que es partida específica
  (examen al 100 %, no es muestreo) de la población que sí se sortea.

**La selección** pasó a una sola pasada sobre la población (antes recorría la población una vez por
cada posición de la muestra: con 20 000 filas y 500 posiciones, diez millones de comparaciones), y
ahora guarda el **arranque aleatorio**: con él y el intervalo, la muestra ejecutada se reconstruye
dos años después, que es lo que pide la NIA 230. También se arregló que marcar partidas específicas
**no** invalidaba la muestra ya ejecutada, aunque le cambiara la población por debajo.

**Contrato nuevo** (`V26__muestreo_nia_530.sql`, ruptura limpia decidida con el usuario): el
cuestionario queda en cuatro decisiones más la justificación, y el `GET` devuelve dos bloques
derivados, `calculo` (cómo sale el tamaño, paso por paso) y `ejecucion` (la corrida, si la hay). La
pantalla de configuración del frontend (Figura 33) **hay que rehacerla**; el contrato está escrito
en `GUIA_ENDPOINTS_FRONTEND.md`.

**Pendiente de validar con el Dr. Mendoza:** el mapeo de niveles de riesgo a porcentajes (100/60/30)
y el 50 % de otros procedimientos sustantivos. Son los valores habituales de la literatura y es
criterio profesional, no una cuenta: están en un solo lugar (`ModeloMuestreoMum`) por si hay que
moverlos. La **evaluación** de los resultados de la muestra —proyectar las incorrecciones
encontradas, NIA 530 ¶14-15— sigue sin implementarse: es la otra mitad de la norma y el siguiente
paso natural de este módulo. **[ACTUALIZACIÓN 2026-09-29] Fuera de alcance, por decisión:** en las reuniones
con los tutores quedó que el sistema cubre **solo la planificación**. Evaluar la muestra es ejecución, así que
no se implementa; 4.2 termina, a propósito, en diseñar la prueba y seleccionar la muestra.

`ModeloMuestreoMumTest` suma 21 tests unitarios puros (sin Spring: son cuentas).
`MuestreoControllerTest` queda en 26.

**Simplificación, el mismo día (`V27__muestreo_una_sola_fuente.sql`).** El usuario pidió dejar solo los
campos que valen. La V26 guardaba cuatro columnas para describir una corrida ejecutada
(`valor_poblacion_sujeta_muestreo`, `intervalo_muestreo_calculado`, `tamano_muestra`,
`arranque_aleatorio`), y tres de las cuatro son **derivadas** de datos que ya están en la fila.
Guardarlas no agregaba nada y repetía el patrón que causó el bug que esta misma sesión arregló: dos
fuentes para el mismo número. Acá ni siquiera pueden separarse, porque cualquier cambio que afecte el
cálculo ya borra la corrida entera — mientras hay corrida, lo guardado y lo calculado son iguales por
construcción. Quedó **solo `arranque_aleatorio`**, que es lo único que no se puede recalcular (es el
azar) y de paso marca que la muestra se ejecutó. `EjecucionMuestreoDto` bajó de 5 campos a 2, y
`calculo` devuelve el factor de expansión en `null` cuando no se espera ninguna incorrección, que es el
caso habitual. Diagramas de clases de la tesis actualizados (`docs/tesis/uml/`, los derivados con `/`).

---

### 2026-09-22 — Advertencia antes de subir el MPA

Pedido del usuario: avisar, antes de subir el MPA, si alguna fase anterior sigue etiquetada como
"Por iniciar". El memorándum de planificación resume el trabajo previo; si la mitad de ese trabajo
figura como no empezado, el documento dice algo que la propia herramienta contradice.

**Dónde vive el aviso: en el estado, no en un endpoint nuevo.** `GET /fases/{id}/mpa` ya lo pide la
pantalla del MPA al cargar, así que `MpaResponse` suma un campo `advertencia`. La pantalla lo tiene
**antes** de subir nada y sin una llamada de más; y como `POST /mpa/final` devuelve ese mismo objeto,
el aviso vuelve también después, para quien entró directo a subir el archivo sin mirar la pantalla.

**Es advertencia, no bloqueo** (y está escrito en el javadoc de `AdvertenciaFasesPrevias`, para que
no se "corrija" más adelante): hay motivos legítimos para adelantar el MPA —un equipo que documenta
en otro orden, una sub-fase que no aplica al encargo— y el sistema no está para decidir eso. La
subida funciona igual; hay un test que lo fija.

**Detalles que importan:**

- `advertencia` es `null` cuando no hay nada pendiente, no una lista vacía: la pantalla pregunta una
  sola cosa.
- "Por iniciar" es `estado IS NULL`, no un cuarto valor del enum. Una sub-fase **preparada** ya no
  entra al aviso aunque no esté aprobada: es trabajo hecho y entregado. Una **observada** tampoco —
  alguien la trabajó y el revisor la devolvió, que es un problema distinto del que este aviso señala.
- El `mensaje` viene armado del servidor y nombra hasta **tres** sub-fases; de ahí en adelante manda
  el número. Con un proyecto recién creado son diez, y enumerarlas todas da un aviso que nadie
  termina de leer. La lista completa viaja igual en `fases`.
- `FaseService.previasPorIniciar` quedó genérico (cualquier sub-fase puede mirar hacia atrás), pero
  el texto del mensaje vive en `MpaService`, que es de quien es el criterio.

`MpaControllerTest` suma 5 tests: las 10 pendientes de un proyecto nuevo, que la subida no se
bloquea, que una fase preparada sale del aviso, que sin pendientes no hay advertencia, y el singular
del mensaje con una sola pendiente.

**357 tests.**

---

### 2026-09-22 — Rangos de fecha: que no se puedan ni elegir

Pedido del usuario: los intervalos inválidos ya se rechazaban al guardar, pero avisar recién ahí le
hace perder el tiempo a quien ya eligió las dos fechas. Que el calendario no deje elegirlas.

**La parte del backend.** La sub-fase 2.2 (Tiempo y recursos) **no validaba ninguna de sus cinco
fechas**: un fin anterior al inicio entraba, quedaba guardado, y el borrador del MPA lo imprimía tal
cual. Ahora `TiempoRecursoService` valida los dos rangos —el del encargo y el del trabajo de campo—
y responde 400 "Fechas inválidas". El proyecto ya lo hacía desde el baseline
(`ProyectoService.validarFechas`).

La regla vive en los dos lados a propósito: lo que solo valida el cliente no está validado. La
pantalla evita el viaje perdido; el backend evita el dato malo.

**Dos decisiones del usuario, para no inventar reglas:**

- **Solo los dos pares.** Que el trabajo de campo caiga dentro del período del encargo, o que la
  reunión de cierre venga después, parece razonable pero es una suposición sobre cómo trabaja cada
  equipo. Una regla que el sistema impone sin que nadie la haya pedido es un obstáculo, no una
  ayuda. Lo único que no puede pasar es que un rango termine antes de empezar.
- **Una fecha sola es válida.** Inicio sin fin, o al revés: la pantalla se llena de a poco y guardar
  a medias es normal. Solo se comparan cuando están las dos.

`AlcanceControllerTest` suma 3 tests: los dos pares invertidos, y uno que fija lo que **no** se
valida (fechas sueltas y órdenes poco habituales se guardan sin error).

**La parte del frontend** (repo `sad-ucb-frontend`, con autorización del usuario) está en su propio
`NEXT_STEPS.md`: los cuatro rangos de la aplicación —proyecto nuevo, editar proyecto, 2.2 y el
filtro de la bitácora— ahora se limitan entre sí con `:min-date` / `:max-date`. 11 tests nuevos.

**360 tests.**

**352 tests.**

---

### 2026-09-22 — Solo el autor borra su evidencia, y es borrado lógico

Pedido del usuario: si un usuario sube un documento en cualquier apartado que lo permita, cualquier
otro usuario podía borrarlo. Pidió que solo pueda borrarlo quien lo subió, y que el borrado sea
lógico, no físico.

Confirmado el bug: `DELETE /evidencias/{id}` solo exigía `esMiembroDeEvidencia` —ser miembro del
**proyecto**, sin mirar quién subió el archivo—. Cualquier SENIOR, JUNIOR, GERENTE o SUPERVISOR
podía borrar lo que hubiera subido cualquier otro miembro. El `@proyectoSecurity` de `diccionario`
(la biblioteca de plantillas/normativa, ADMINISTRADOR-only para subir y borrar) no tiene este
problema, así que quedó fuera del alcance.

**Autoría** (`ProyectoSecurity.esAutorDeEvidencia`, mismo patrón que `esInvitado`): compara
`evidencia.subidoPor` contra el usuario autenticado. El `@PreAuthorize` del DELETE ahora exige
`esMiembroDeEvidencia AND esAutorDeEvidencia`. Sin excepción por rol —ni GERENTE/SUPERVISOR
(revisor) ni ADMINISTRADOR—: ninguna se pidió, y con el borrado ya lógico un archivo mal subido no
queda atrapado para siempre si hiciera falta revisarlo por otra vía.

**Borrado lógico** (`V28__evidencia_borrado_logico.sql`): `evidencia` suma `eliminado_en` (NULL =
vigente, mismo criterio que `fase.estado` NULL = "Por iniciar") y `eliminado_por`. `eliminar()` ya
no llama a `storageService.borrar()` ni a `evidenciaRepository.delete()` — marca las dos columnas y
nada más. El archivo original **no se toca** en el storage.

Las consultas existentes se adaptaron para que una evidencia borrada desaparezca de todos lados
igual que antes desaparecía con el borrado físico:

- `EvidenciaRepository.buscar()` (el listado del proyecto, y los anexos del borrador del MPA que
  reutilizan el mismo método) suma `AND e.eliminadoEn IS NULL`.
- `obtenerEvidencia()` (usado por descargar y por borrar) pasa a `findByIdAndEliminadoEnIsNull`:
  descargar o volver a borrar una evidencia ya borrada da 404, igual que si nunca hubiera existido.

`EvidenciaControllerTest` suma 5 tests (otro miembro no puede, un revisor tampoco, un ajeno al
proyecto tampoco, borrar dos veces da 404 la segunda vez) y el test de ciclo de vida existente
ahora comprueba también que, tras borrar, descargar da 404 y la fila sigue viva con el rastro de
quién y cuándo.

**La parte del frontend** está en el `NEXT_STEPS.md` de `sad-ucb-frontend`: el botón de borrar ya
no aparece si no sos el autor, en las tres pantallas que lo muestran.

**El mismo día, el usuario preguntó si esto quedaba en la bitácora que ven los administradores.**
No quedaba: `EvidenciaService.eliminar` no tenía `@Auditable`, el mecanismo que alimenta
`auditoria_log` (ver `AuditoriaLogAspect`). Se agregó `@Auditable(accion = "EVIDENCIA_ELIMINADA")`,
mismo patrón que `FASE_PREPARADA`/`PROYECTO_ELIMINADO`.

Un detalle que vale la pena dejar escrito: `eliminar` pasó de devolver `void` a devolver
`EvidenciaResponse` (el controlador sigue respondiendo 204 sin cuerpo, descarta el valor a
propósito) para que `AuditoriaLogAspect` pueda sacar el `proyectoId` del resultado
(`EvidenciaResponse implements TieneProyectoId`, mismo mecanismo que `FaseResponse`). Con
`PROYECTO_ELIMINADO` eso no es posible —la fila ya no existe cuando el aspecto se ejecuta
(`@AfterReturning`), y ese log queda con `proyecto_id = null`, documentado en su momento—, pero acá
sí: el borrado es lógico, la fila sigue existiendo, así que el registro sale completo y filtrable
por proyecto como cualquier otro. Verificado en vivo contra el backend de desarrollo: subir un
archivo, borrarlo, y `GET /auditoria?accion=EVIDENCIA_ELIMINADA` trae la fila con `proyectoId`
correcto, `usuarioEmail` resuelto y `detalle: {"id": <evidenciaId>, "usuarioId": <quien borró>}`.

`EvidenciaControllerTest` suma un test (`borrarQuedaRegistradoEnLaBitacoraConElProyecto`).


**365 tests.**

---

### 2026-09-22 — Los campos numéricos de la materialidad (4.1) ahora se validan

A raíz de una pregunta del usuario ("¿está bien que el valor base permita negativos?"). **No estaba
bien, y la única defensa era el frontend:** `MaterialidadRequest` no validaba nada de los siete
campos numéricos, así que por la API se podía guardar una base negativa, con una materialidad
negativa como resultado, sin ningún error.

- **Piso en 0** en los siete campos: el valor base, los dos rangos PIE, los dos porcentajes y los dos
  redondeos.
- **Techos, que salen de las columnas** (V1 y V15). Sin ellos, un valor que no cabía era un 500 al
  insertar:
  - los tres montos, `NUMERIC(14,2)`: hasta 999.999.999.999,99;
  - el rango PIE, `NUMERIC(5,2)`, en **puntos porcentuales**: hasta 100;
  - los dos porcentajes, `NUMERIC(5,4)`, en **fracción**: hasta 1. Mandar 75 por 75 % ya no pasa.
- Da 400 con `title: "Error de validación"` y `detail` `"campo: mensaje"`, como el resto.
- 3 tests en `MaterialidadControllerTest`. Se comprobó que los dos de validación **fallan contra el
  DTO anterior**. El tercero, con los bordes exactos (0, 100, 1,0 y el mayor monto), pasa en ambos
  a propósito, porque fija que lo válido siga siendo válido.
- Un detalle de los tests: hay que mandar `empresaPie`. Es un `boolean` primitivo y, sin él, el PUT
  responde 400 "Cuerpo inválido" antes de llegar a la validación, así que un test sin ese campo
  pasaría (o fallaría) por un motivo equivocado.

**Suite completa: 373 tests, 0 fallos.**

### 2026-09-23 — El % seleccionado tiene que caer dentro del rango PIE

Pedido del usuario: la materialidad dejaba guardar un % seleccionado fuera del rango PIE elegido (por
ejemplo, 5 % con un rango de 0,5 % a 2 %). Quedaba sin validar en las dos capas.

- **`MaterialidadService.validarPorcentajeDentroDelRango`**: `porcentajeSeleccionado` va en fracción
  y el rango en puntos porcentuales, así que se pasa a puntos antes de comparar. Los **bordes cuentan
  como dentro**. Sin los tres valores, o con el rango invertido, no compara: ese es otro error y no se
  inventa uno acá. Antes de aplicarla se comprobó que no hay ningún dato real fuera de rango en la base
  de desarrollo, y que los tests y el ensayo existentes quedan dentro (el ensayo usa 5 % en 3–5, o sea,
  justo en el borde).
- **`CampoInvalidoException`** (nueva) para reglas que cruzan campos y que Bean Validation no puede
  expresar por campo. Se responde igual que el resto: 400, `title: "Error de validación"` y `detail`
  `"campo: mensaje"`, para que el frontend lo ponga junto al campo.
- 3 tests nuevos en `MaterialidadControllerTest` (fuera de rango por encima y por debajo, bordes exactos,
  sin rango o con el rango invertido). Se comprobó que el primero falla sin la regla.

**Suite completa: 376 tests, 0 fallos.**

### 2026-09-23 — El rango del % de desempeño (V29)

Pedido del usuario, a partir de un ejemplo de la cátedra: en la **materialidad de desempeño** se
**elige primero un rango** ("rango % para no PIE": 70 % a 80 %) y después el % usado dentro de él
(75 %), que da el monto (1.965.926 × 75 % = 1.474.444 en el ejemplo). Es el mismo esquema que el rango
PIE de la materialidad global.

- **`V29__materialidad_rango_desempeno.sql`**: `rango_desempeno_min` y `rango_desempeno_max`,
  `NUMERIC(5,2)` como el rango PIE, en puntos porcentuales. **Nullable a propósito**: las filas
  existentes ya tienen `porcentaje_desempeno` sin rango y no se les inventa uno. Aplicada contra la base
  de desarrollo.
- `MaterialidadRequest` y `MaterialidadResponse` suman los dos campos, con el mismo piso (0) y techo
  (100) que el rango PIE.
- **La regla "el % cae dentro de su rango"** ya existía para el % seleccionado (2026-09-22) y ahora se
  generaliza: `validarDentroDelRango`, con el nombre del campo y de su rango en el mensaje
  (`"porcentajeDesempeno: El % de desempeño (60 %) tiene que estar dentro del rango de desempeño (70 % – 80 %)"`).
  Los bordes cuentan como dentro.
- **El API no obliga a tener el rango.** Se descartó exigirlo: habría rechazado al volver a guardar las
  filas que ya tienen % de desempeño sin rango, un cambio de contrato por una regla que no existía
  cuando se escribieron. Que se elija **antes** lo exige la pantalla.
- 4 tests nuevos en `MaterialidadControllerTest` (se guarda y se devuelve; fuera de rango por arriba y
  por abajo; bordes y sin rango; límites del propio rango).

**Suite completa: 380 tests, 0 fallos.**

### 2026-09-23 — El modelo, contrastado con el papel de trabajo de la cátedra

El usuario mostró **de dónde salían los campos del cuestionario viejo**: un papel de trabajo de su
cátedra, diez filas pregunta/respuesta, para una prueba de existencia de cuentas por cobrar. No venían
del mockup, como decía la nota del 2026-09-22 (ya corregida ahí).

**El caso de ese papel, corrido por el sistema tal como está** (proyecto temporal que se borró):

| Su papel | El sistema |
|---|---|
| Riesgo de incorrección material: **Alto** | `riesgoIncorreccionMaterial: ALTO` |
| Reducción por pruebas de controles: **Ninguna** | (ya dentro del riesgo de incorrección material) |
| Reducción por otros procedimientos: **Limitado** | `otrosProcedimientosSustantivos: false` — ver la nota de abajo |
| Factor: *"se usará el **95 %** o **3,0**"* | riesgo de aceptación **5 %**, factor **3,00**, derivados |
| Valor monetario de la población: **4.009.500** | sale de los saldos importados: 4.009.500,00 |
| Partidas específicas: **72.796,91** | 72.796,91 → población sujeta a muestreo 3.936.703,09 |
| Materialidad de ejecución: **1.965.926** | ídem |
| Desviaciones esperadas: **Ninguna** | `incorreccionEsperada: 0` |
| — | intervalo **655.308,67**, tamaño **7** |

**El sistema deriva el mismo 95 % y el mismo 3,0 que ese papel escribe a mano.** Es la mejor
validación que tuvo `ModeloMuestreoMum` hasta ahora: no reproduce una tabla publicada en abstracto,
reproduce el número que la cátedra usó en un caso concreto, y de paso el intervalo y el tamaño que de
ahí salen. Queda como `ModeloMuestreoMumTest.reproduceElCasoDelPapelDeLaCatedra`.

**Dos cosas que el papel tiene y el sistema no, anotadas sin resolver:**

- **"Finalidad de la prueba"** (*"Asegurar la existencia de cuentas a cobrar mediante selección de una
  muestra de saldos y envío de cartas de confirmación"*) y **la afirmación que se prueba**
  (*"Existencia"*) no tienen dónde guardarse. `justificacion` es lo más cercano y no es lo mismo.
- **"Reducción del riesgo por otros procedimientos"** admite en el papel al menos tres respuestas
  (Ninguna / Limitado / …) y acá es un **sí o no** (100 % o 50 %). Ojo con esto en la demostración:
  el papel contesta *"Limitado"* pero después usa el factor **sin** reducción, así que el caso se
  reproduce con el checkbox **desmarcado**. Marcarlo da factor 2,31 y muestra de 5 en vez de 7.
  Un tercer nivel intermedio exigiría inventar un porcentaje sin fuente, que es justo lo que el
  usuario ya objetó una vez; si hace falta, que salga de su material o del Dr. Mendoza.

### 2026-09-23 — La materialidad de desempeño cuando no hay redondeo

El usuario mandó el cálculo de materialidad de **BEBA**, que es el par del caso MACOFI ya analizado. Los dos
llegan al mismo sitio por caminos distintos, y ahí apareció el defecto: **MACOFI redondea y BEBA no**.

`valorDesempenoCalculado` salía **siempre** de `valorRedondeado`. Como BEBA no redondea nada —saca el
desempeño del valor con todos sus decimales, 1.965.925,82 × 75 % = 1.474.444,37—, esa práctica se guardaba
con el desempeño en `null` **sin decir por qué**. Ahora `baseDeDesempeno` usa el redondeo si lo hay y, si no,
el valor calculado. Cuando hay redondeo manda el redondeo, así que MACOFI sigue dando 11.250.

Un test nuevo en `MaterialidadControllerTest` con los números de BEBA, y el de MACOFI quedó rotulado como su
par. La regla está en un solo lugar y el frontend la refleja (`lib/materialidad.ts`, `baseDeDesempeno`).

**Suite completa: 382 tests, 0 fallos.**

### 2026-09-23 — Materialidad específica por cuenta (V30)

Pedido del usuario a partir del cálculo de BEBA, que trae la fórmula escrita en la celda:

    materialidad específica = materialidad de desempeño x RAIZ(saldo de la cuenta / base)
    1.474.444,37 x RAIZ(10.255.048,79 / 98.296.291,08) = 476.243,09

Las **cuatro filas** de su ejemplo dan exacto, y el caso MACOFI da su 7.908,86 con otra base. No es una
interpretación nuestra: es su fórmula.

- **Son varias cuentas, no una** — de ahí `materialidad_especifica` (tabla) y no unas columnas más.
- **`base_materialidad_especifica` es el denominador y lo elige el auditor**: BEBA usa los ingresos y MACOFI
  el total del activo, cuyo punto de referencia era otro. Su papel rotula esa columna "INGRESO /ACTIVO", o
  sea que se decide, no se deriva del punto de referencia. Va en `materialidad`: es una sola para todas.
- **El monto no se guarda.** Es función pura del desempeño, el saldo y la base; un derivado guardado es un
  derivado que algún día queda desincronizado (mismo criterio que la V19 y que el cálculo del muestreo).
  Viaja calculado en la respuesta y es `null` mientras falte el desempeño o la base.
- La materialidad de desempeño que se usa es la **redondeada si la hay, y si no la calculada**: la misma
  regla de `baseDeDesempeno`, porque BEBA no redondea y MACOFI sí.
- **Reemplazo completo** como los competidores de 1.1, con una diferencia: `null` **no** es lista vacía.
  Omitir el campo deja lo que había, para que un cliente viejo que no lo manda no borre las cuentas de nadie.

6 tests nuevos en `MaterialidadControllerTest`, incluidos los dos casos de la cátedra con sus montos.

**Suite completa: 388 tests, 0 fallos.** La migración más alta aplicada es **V30**; la próxima libre es **V31**.

### 2026-09-23 — La ficha de la prueba del muestreo (V31)

La hoja MUESTREO del caso MACOFI tiene **dos mitades**. La de abajo —intervalo, tamaño, selección— ya
estaba. La de arriba describe **qué prueba es**, y no existía: sus siete respuestas caían todas en el único
campo `justificacion`, que había quedado de cajón de sastre. Son lo que convierte la sub-fase en un papel de
trabajo de verdad y lo que un revisor necesita para saber qué se probó.

Siete columnas nuevas, todas `TEXT` y opcionales: `finalidad_prueba`, `cuenta_examinada`, `objetivo_prueba`
(la afirmación), `poblacion_probada`, `unidad_muestreo`, `procedimiento` y `definicion_error`.
`justificacion` **se queda como está** —el juicio profesional detrás del cuestionario, NIA 230— y no se
reparte entre ellas.

`TEXT` y no `VARCHAR(n)` a propósito: son respuestas en prosa y de largo imprevisible, y un `VARCHAR` corto
repetiría el problema que costó la V16 (`estructura_propiedad` de 60 caracteres, que daba un 500 opaco al
escribir una frase honesta). El tope lo pone `@Size(max = 5000)` en el DTO, así que pasarse da **400
nombrando el campo**.

**No entran en ningún cálculo**, y hay un test que lo fija: con la ficha llena, el factor sigue saliendo del
riesgo y nada más. 4 tests nuevos en `MuestreoControllerTest`.

**Suite completa: 392 tests, 0 fallos.** La migración más alta aplicada es **V31**; la próxima libre es **V32**.

### 2026-09-24 — La matriz de riesgos se queda con la NIA, no con el papel

Se midió y se decidió. La matriz del caso MACOFI coincide con la nuestra en **3 de 9 casos**: la suya es
**el menor de los dos** (control bajo → riesgo bajo, sin importar el inherente) y la nuestra nunca baja de
la mitad.

**Cuántos datos afectaba**, medido contra la base de desarrollo antes de decidir: de 97 proyectos, solo **5
riesgos están valorados**, en dos proyectos —uno de ensayo y el del usuario, `completo`—, y **4 cambiarían**.
O sea: el cambio era barato. No se descartó por costo sino por criterio.

**La decisión del usuario fue quedarse con la lectura de la NIA 200** y cambiarla solo si la cátedra lo pide
de forma explícita. El razonamiento quedó escrito en el javadoc de `ModeloRiesgoAuditoria.incorreccionMaterial`,
junto a la tabla, que es donde alguien lo va a buscar — y no solo acá, que es donde nadie mira cuando está
leyendo código.

**Lo que hay que saber si alguien compara resultados:** esto alimenta el factor de 4.2 y por lo tanto el
tamaño de la muestra. Con los datos del caso MACOFI, su papel llega a riesgo bajo y saca 136 elementos; este
modelo da moderado y 242. La diferencia sale de la matriz, no de un error de cálculo.

**Sin cambios de código.** Solo documentación.

### 2026-09-24 — La revisión de la población, con aritmética en vez de IA

Decisión del usuario tras varias vueltas: **el punto 2 de la IA se muda de 4.2 a 5.1** (programas de
auditoría, con RAG sobre las NIA 330). Lo que queda en 4.2 es lo que siempre fue en realidad — cuentas.

`GET /fases/{id}/muestreo/revision`, calculado al vuelo y sin guardar nada. **Ninguna regla inventa un
umbral**: las dos que tienen uno lo toman del modelo —el intervalo de muestreo y la materialidad de
ejecución— y, si el cuestionario está incompleto, **no se aplican** en vez de recurrir a un número de
reemplazo. Las otras son hechos: negativos, ceros y códigos repetidos.

**Señala, no marca.** Confirmar una partida específica sigue siendo `POST /partidas-especificas`, y hay un
test que lo fija. No toca `candidato_ia`, que es de la IA: el diseño pide explícitamente no fusionarlas.

**Una regla se cayó al probarla contra datos reales, y vale anotar por qué.** El "importe sin centavos en
una población que sí los tiene" marcaba **93 de las 462 filas** de la planilla de BEBA —el 20 % de esa
cartera no tiene centavos— y ahogaba a los 11 candidatos de verdad. La intuición contable era correcta
(un importe redondo entre importes precisos huele a estimación) pero **solo dice algo cuando los redondos
son raros**, y ahí no lo son. Pasó a ser `importesSinCentavos`, un recuento agregado: la información queda,
el ruido no. De 103 candidatos a 11.

**Validación que no esperaba:** el primer candidato que el detector devuelve sobre la planilla de BEBA es
*Daniel Farafa, 72.796,91* — exactamente la partida que la práctica de la cátedra marcó a mano como
específica.

14 tests unitarios de las reglas y 6 de integración del endpoint.

### 2026-09-24 — El Excel de población: el formato se decide por el contenido, y la cabecera puede estar más abajo

Dos defectos del mismo tipo, encontrados al revisar si el paso 1 de 4.2 aceptaría cualquier planilla real. Los
dos **rechazaban archivos válidos**, que es peor que aceptar uno malo: el usuario ve un "no" sobre algo que
está bien.

**1 · `validarArchivoXlsx` comparaba `archivo.getContentType()` contra una cadena.** Ese MIME lo declara el
cliente, y en Windows el navegador lo saca del registro: el mismo `.xlsx` pasa desde una máquina con Excel
instalado y no desde una sin él. Comprobado contra el backend corriendo, con la planilla real de la cátedra y
los mismos bytes: 200 con el MIME de Excel, 400 con `application/octet-stream`.

Ahora se mira la **firma del archivo** —`PK\x03\x04`, el ZIP que hay debajo de todo OOXML— en
`validarYLeerXlsx`. Entra también el `.xlsm`, que POI ya leía y solo bloqueaba su MIME. Y se gana precisión al
rechazar: un `.xls` se reconoce por su firma OLE2 (`D0 CF 11 E0`) y el mensaje dice **qué hacer**, no solo que
no. El tamaño se sigue comprobando antes de leer los bytes, que es lo único que tiene sentido mirar sin cargar
el archivo en memoria.

Consecuencia que hubo que perseguir: la evidencia se archivaba con el MIME del navegador y
`EvidenciaService` no acepta `octet-stream`. Sin tocar eso, la importación parseaba bien y fallaba al
archivar. Se guarda `MIME_XLSX`, que es lo que el contenido ya demostró ser.

**2 · `MAX_FILAS_PREVIEW = 15`, sin forma de ver más.** El cliente arma el desplegable de "fila de la
cabecera" con lo que trae la vista previa, así que una planilla con carátula era imposible de mapear. Ahora
son 30 por tanda y `previsualizar` acepta `desdeFila` (1-based); la respuesta suma `desdeFila`, `hastaFila` y
`totalFilas` para que el cliente sepa si quedan más. Una tanda más allá del final devuelve cero filas, no un
error.

**De paso, un 500 que nadie había visto.** `parsearConMapeo` solo atrapaba `IOException`, así que un ZIP que
no es un libro de Excel —pasa la firma, muere dentro de POI— daba 500 al importar. La vista previa lo
convertía en 400 desde el principio; la importación no. Ahora son simétricas.

**Y un tercero, encontrado al verificar los dos primeros.** `totalFilas` salía de `getLastRowNum()`, que
cuenta las filas que existen como objeto: la planilla de BEBA termina en la 472 y declara **1000**, porque
arrastra cientos formateadas y vacías. El usuario leía "mostrando las filas 1–30 de 1000" sobre un archivo de
472, y el botón de ver más seguía ofreciendo tandas en blanco mucho después del final. Ahora se busca la
última fila con algo escrito, recorriendo desde el final hacia atrás para cortar enseguida en el caso normal.

**10 tests nuevos** en `MuestreoControllerTest` (46 en la clase, **417 en total**), entre ellos los tres
defectos escritos como test: el `.xlsx` declarado `octet-stream` que ahora se previsualiza y se importa, el
encabezado en la fila 22 que antes no aparecía en ninguna tanda, y el total que ignora los renglones vacíos
del final.

### 2026-09-24 — `ProyectoResponse` expone `creadoEn`

El campo existe en `proyecto` desde el baseline y lo escribe `@PrePersist`, pero nunca había salido por la
API. El frontend lo pidió para mostrarlo en el detalle del proyecto. Cambio aditivo: un componente más en el
record, sin migración ni tocar la entidad.

Vale anotar **qué tipo es**, porque es lo único que se puede hacer mal desde el cliente: `OffsetDateTime`, o
sea un instante con zona, no un `LocalDate` como `fechaInicio`/`fechaFin`. El test nuevo no fija el valor
—sería la hora de correrlo— sino que **viaje y parsee como instante**, que es lo que distingue los dos casos.

**418 tests** (39 en `ProyectoControllerTest`).

### 2026-09-28 — Diccionario: `detalle` (V32) y `PUT /diccionario/{id}`

- **V32** agrega `diccionario_documento.detalle TEXT`: la descripción de texto libre. Se llama así porque
  `descripcion` ya existe y es la **sección** que agrupa el listado (el nombre de la columna es histórico; el
  javadoc de la entidad y del DTO lo dicen).
- **`PUT /diccionario/{id}`** (ADMINISTRADOR), JSON validado con `@Valid`: nombre, sección, detalle y, en un
  video, la url. No cambia categoría ni archivo, y por eso no toca `estado_ia` ni los fragmentos: el servicio de
  IA fragmenta el archivo, no sus datos. Un documento con url responde 400 diciendo cómo cambiar el archivo.

**Dos arreglos del alta, de paso, porque ahora comparte las reglas con la edición** (`asignarTextos`):

- **Un nombre de más de 200 caracteres respondía 500.** Los `@RequestParam` del multipart no se validaban, y la
  violación del `VARCHAR(200)` caía en el manejador genérico. Un `@Size` en el parámetro tampoco sirve: produce
  `HandlerMethodValidationException`, que este proyecto no maneja y también termina en 500. Se valida en el
  servicio con `CampoInvalidoException`. Comprobado por mutación: sin la validación, el test ve el 500.
- **La url de un video aceptaba cualquier esquema**, incluido `javascript:`, que usado como enlace ejecuta código
  en el navegador de quien lo abre. El frontend ya lo impedía; el backend ahora también, al agregar y al editar.

**430 tests** (12 nuevos en `DiccionarioControllerTest`). La migración más alta aplicada es **V32**; la próxima libre
es **V33**.

### 2026-09-28 — IA, punto 1: sugerencias de riesgos en 4.3

Implementado de punta a punta con Ollama. Contrato y reglas en `HANDOFF.md` §7 (actualización del 2026-09-28).

- **Endpoint:** `POST /api/v1/fases/{id}/riesgos/sugerencias-ia` (`SugerenciaRiesgoService`). No guarda riesgos: la
  sugerencia aceptada entra por el alta normal con `sugeridoPorIa: true` (`RiesgoRequest`, nuevo componente al final;
  solo al crear).
- **Sin `@Transactional`** en el servicio a propósito: la consulta tarda ~1 minuto y no tiene sentido tener una
  conexión del pool tomada todo ese tiempo por unas lecturas.
- **Enmascarado** en `shared/ia/Enmascarador` (reversible, en memoria, por petición). Registra lo que el sistema
  *sabe* que es un nombre (campos tipados); no intenta reconocer nombres en texto libre.
- **`rag_consulta_log`** tiene por fin su entidad (`shared/ia/RagConsultaLog`), escrita enmascarada.
- **`IaClient`** suma `extraerTexto` y `sugerirRiesgos`; `DocumentoNoProcesableException` expone el motivo sin el
  encabezado, para listarlo en `cuestionariosOmitidos`.
- **Nueva excepción:** `BaseConocimientoVaciaException` → 409 «Base de conocimientos vacía».
- **Tests:** `EnmascaradorTest` (9), `SugerenciaRiesgoIaTest` (7, contra el servicio de IA falso, ahora compartido en
  `src/test/.../shared/ia/ServicioIaFalso` con respuestas por ruta) y 3 más en `RiesgoControllerTest`. Suite
  completa: **454 tests, 0 fallas**. Mutación: mandar el perfil sin enmascarar hace fallar el test central.
- **De punta a punta contra lo real** (backend + servicio de IA + Ollama + pgvector): 15 comprobaciones, entre ellas
  que el registro no contiene la razón social, el competidor ni el nombre del usuario. 47–80 s por consulta.
- Borrar un proyecto con consultas registradas funciona: `rag_consulta_log.proyecto_id` pasa a NULL (V11).

**Pendiente:** el punto 2 (procedimientos en 5.1) y su formulario. El enmascarado y el registro ya están listos para
reusarse; el CHECK de `tipo_consulta` todavía no admite un tipo para procedimientos (hará falta una migración).

### 2026-09-29 — Programa de auditoría (5.1), IA punto 2, y la justificación de la aceptación

- **V33** (ya aplicada en la base local, no editar): tabla `procedimiento_auditoria`, columna
  `justificacion_aceptacion` en `riesgo`, y el CHECK de `rag_consulta_log.tipo_consulta` admite
  `SUGERENCIA_PROCEDIMIENTO`.
- **Módulo `programa`**: `ProcedimientoService` (CRUD, vínculos restringidos al mismo proyecto, bloqueo optimista),
  `SugerenciaProcedimientoService` (punto 2), `ProcedimientoController`. `ProyectoSecurity.esMiembroDeProcedimiento`.
  Excepciones nuevas: `ProcedimientoNoEncontradoException` (404) y `SinRiesgosEvaluadosException` (409).
- **Reuso:** el armado del enmascarador salió de `SugerenciaRiesgoService` a `EnmascaradoDelProyecto`, para que los
  dos puntos oculten exactamente lo mismo. `HttpIaClient` comparte el POST y la traducción de errores.
- **Justificación** (pedido del usuario): `shared/ia/JustificacionAceptacion`, obligatoria al crear con
  `sugeridoPorIa`, corregible al editar, ignorada en lo cargado a mano.
- **Tests:** `ProcedimientoControllerTest` (9), `SugerenciaProcedimientoIaTest` (4), 3 más en `RiesgoControllerTest`.
  Suite: **469, 0 fallas**. De paso se corrigió un test frágil de `ProyectoControllerTest`: el administrador buscaba
  sus proyectos en la primera página de 200, y la base compartida de la suite ya pasa de 200 proyectos.
- **Pendiente para el MPA:** el borrador `.docx` de 5.2 todavía no incluye el programa de 5.1.

### 2026-09-29 — La IA lee más del proyecto antes de sugerir

Pedido del usuario: que la IA tome en cuenta lo que el equipo ya escribió. `ContextoDelProyecto`
(`modules/riesgo/service`) arma, enmascarado:

- **Materialidad de 4.1** con las cuentas y sus saldos (los montos van tal cual: no identifican a nadie).
- **Alcance y objetivos de 2.1**.
- **Hallazgos** del proyecto, los 5 más recientes (condición; criterio; causa; efecto).
- **Observaciones del revisor** de las sub-fases **no aprobadas**: una aprobada ya se resolvió.
- Solo para 5.1: el **muestreo de 4.2** (cuenta, objetivo, población, tamaño de la muestra), y por riesgo la
  detección aceptada, la estrategia de control y los comentarios.

Viaja en `contexto` de las dos solicitudes al servicio de IA; las respuestas suman `fuentesConsultadas`.
Tests: 2 más en `SugerenciaRiesgoIaTest` (qué llega enmascarado, que la observación de una fase aprobada no llega,
y que sin nada escrito el contexto va vacío) y 1 en `SugerenciaProcedimientoIaTest`.

**Medido contra Ollama:** el prompt pasó a ~1.300 (riesgos) y ~1.400 (procedimientos) de 4.096 tokens: hay margen.
Las sugerencias se nota que lo usan: una sale del hallazgo, otra de la observación del revisor, dos de las
cuentas materiales. Tiempo 90–115 s, porque el modelo quedó con 4,2 de 5,6 GB en la GPU (algo más ocupa memoria de
video en el equipo); con el modelo entero en GPU la mediana medida era de 60 s.

### 2026-09-29 — El borrador del MPA: programa de 5.1, marcas de IA e identidad visual UCB

**Contenido.** Sección nueva **7. Programa de auditoría**, agrupada por ciclo (los sin ciclo al final), con riesgo,
procedimiento, aserción, responsable y Ref. P/T. Las secciones siguientes se renumeraron (8 control interno … 12
honorarios; la remisión de los marcos pasa al **numeral 11**). La sección 5 suma la **materialidad específica por
cuenta**, y cuando la materialidad no se redondeó muestra la calculada con esa aclaración (antes decía «pendiente»
aunque estuviera calculada). Lo que vino de la IA —riesgos de 4.3 y procedimientos de 5.1— lleva un rótulo «IA» y,
debajo de cada tabla, un recuadro con **por qué se aceptó** cada sugerencia.

**Formato, según el Manual de Identidad Corporativa de la U.C.B.:**
- Encabezado con el **iso logotipo horizontal** (recortado a alta resolución de la «tarjeta de atención», pág. 27
  del manual, con su área de seguridad; `src/main/resources/mpa/logo-ucb-horizontal.png`) sobre una línea amarilla,
  como la hoja membretada de la pág. 28. Pie con la institución y «Página X de Y».
- Azul PANTONE 541 para títulos y cabeceras de tabla; amarillo 116 solo como acento (franja bajo el título), nunca
  en texto. Tablas con filas alternas, anchos de columna fijos y la cabecera repetida si la tabla cambia de página.
- Portada con ficha del encargo y un aviso de qué es un borrador y qué significa la marca «IA».
- Montos en formato boliviano con la moneda del proyecto (`Bs 1.965.925,82`), porcentajes (`2 %`) y fechas
  `dd/mm/aaaa`. Firmas como bloque real (línea, rol, nombre y cargo, fecha).
- Tipografía **Calibri**: el manual pide Fedra Sans (y Scala para el logotipo), que no vienen con Windows ni con
  Word; si el documento las pidiera, Word las sustituiría distinto en cada equipo.

**Ojo con la marca:** el manual (pág. 15) dice que las aplicaciones de la marca fuera de las previstas deben
autorizarse por la unidad de comunicación de la regional. Para un prototipo de tesis es razonable, pero antes de un
uso real conviene confirmarlo.

Verificado abriendo el `.docx` en Word y exportándolo a PDF (4 páginas): el campo de página necesitó
`\* MERGEFORMAT`, porque sin él Word lo recalculaba con otro tamaño. Test nuevo en `MpaControllerTest` (sección 7,
agrupación, marcas «IA», justificaciones, logo en el encabezado, pie). Queda el proyecto **233** con datos en todas
las secciones para descargar el borrador de muestra.

### 2026-09-29 — Decisión de alcance: solo planificación

Confirmado por el autor: en las reuniones con los tutores se acordó que el sistema cubre **solo la planificación**
de la auditoría (las cinco fases que terminan en el MPA). Todo lo que es **ejecución** queda fuera, aunque sea el
"paso natural" de algo que ya existe. El caso que lo motivó: la evaluación de los resultados de la muestra (NIA 530
¶12-15: proyectar incorrecciones, límite superior contra la materialidad de ejecución) **no se implementa**; 4.2
termina en diseñar la prueba y elegir la muestra. Mismo criterio para cualquier propuesta futura de registrar
resultados de pruebas, papeles de trabajo de ejecución o conclusiones de auditoría.

### 2026-09-29 — Una consulta a la IA a la vez por sub-fase

`shared/ia/ConsultasIaEnCurso`: los dos servicios de sugerencias toman la sub-fase antes de consultar y la sueltan en
un `finally`. Una segunda consulta para la misma sub-fase mientras la primera sigue (otra pestaña, un compañero,
alguien que volvió a la pantalla) recibe **409 «Consulta en curso»** en vez de quedar en cola detrás de ella en el
modelo, que atiende de a una, para dar las mismas sugerencias el doble de tarde o pasar el tope de espera.

- Se toma después de las validaciones (sub-fase correcta, no aprobada, hay riesgos, hay normas), así que esos errores
  no bloquean nada.
- Una consulta que falla también libera la sub-fase (test `unaConsultaQueFallaLiberaLaSubFase`). Mutación: sin el
  `soltar` fallan 2 tests; sin la comprobación, 1.
- **Vive en memoria**: vale para una instancia. Con varias instancias en Cloud Run, dos consultas a la misma sub-fase
  podrían caer en instancias distintas. Un bloqueo en la base obligaría a tener una conexión tomada durante el minuto
  de la consulta, que es lo que los servicios evitan. Para la demostración (una instancia) alcanza; revisar al
  desplegar.

Suite: **475 tests, 0 fallas**. Del lado del frontend, el resultado de la consulta además sobrevive a salir de la
sub-fase y volver (ver su NEXT_STEPS).

### 2026-09-29 — El responsable de un procedimiento es texto (V34)

`V34__procedimiento_responsable_texto.sql`: `procedimiento_auditoria.responsable VARCHAR(260)` reemplaza a
`responsable_id` (se copió el nombre del usuario y se borró la columna). Motivo: el responsable suele ser alguien del
equipo del encargo de 2.1, que puede no tener cuenta en el sistema. `ProcedimientoRequest.responsable` con
`@Size(max = 260)`, sin validación contra los miembros; la pantalla ofrece el equipo de 2.1 y los miembros. El
borrador del MPA lo imprime tal cual. Test nuevo `elResponsableEsTextoLibreConTope`.

Suite completa: **476 tests, 0 fallas**.

### 2026-09-30 — Recordatorio del revisor (primera observación de auditoría tras la presentación)

`POST /proyectos/{id}/recordatorio`, solo revisor: `FaseService.recordarPendientes` notifica a los operativos las
sub-fases por iniciar y observadas (las que están en revisión no: ahí debe el revisor). Devuelve
`{proyectoId, fasesPendientes, avisados}`; sin pendientes no avisa a nadie. Queda en la bitácora como
`RECORDATORIO_ENVIADO`. La notificación va sin `faseId`. Tests: `elRecordatorioAvisaALosOperativosLasSubFasesSinPreparar`,
`elRecordatorioEsSoloDelRevisor`.

El resto de las observaciones (rol Socio y tres firmas, fase 5 reordenada, muestreo aleatorio simple, riesgos por
ciclo, varias aserciones, versiones de adjuntos) está planificado en el `NEXT_STEPS.md` del frontend, entrada del mismo día.

### 2026-09-30 — V35: riesgo por ciclo, varias aserciones, resultado normalizado (auditoría, lote 2)

`V35__riesgo_ciclo_aserciones_resultado_normalizado.sql`:

- `riesgo.ciclo_id` (FK a `ciclo_auditoria`, ON DELETE SET NULL) reemplaza a `riesgo.categoria`. La migración convierte
  cada categoría escrita en un ciclo del proyecto (reusa el que coincide sin mirar mayúsculas) y borra la columna.
  `RiesgoRequest.cicloId` se valida contra el proyecto (400 `cicloId: …`); `RiesgoResponse` trae `cicloId` y
  `cicloNombre`. `Riesgo.ciclo` es una asociación EAGER de solo lectura para el nombre (MPA e IA leen la entidad).
- `GET /fases/{id}/riesgos/mapa-calor?cicloId=` cuenta solo ese ciclo.
- Sugerencias de riesgo: `SolicitudSugerenciasRiesgo.ciclos` (nombres, sin enmascarar) va al servicio de IA como
  `ciclos`; la respuesta trae `cicloId`/`cicloNombre`, resueltos por nombre, o `null`.
- `procedimiento_asercion` (tabla, `@ElementCollection` EAGER) reemplaza a `procedimiento_auditoria.asercion`:
  `aserciones` es una lista en el pedido y en la respuesta (orden del enum, sin repetir). La sugerencia de
  procedimiento trae `aserciones` (la única que da la IA, o vacía) y `cicloId` (el del riesgo).
- `materialidad.resultado_normalizado`, `.resultado_normalizado_desempeno` y `materialidad_especifica.resultado_normalizado`:
  datos del auditor, admiten negativos, no entran en ningún cálculo. Salen en el borrador del MPA.
- Borrador del MPA: columna «Ciclo» en la tabla de riesgos y «Aserciones» en el programa.

Suite: **484 tests, 0 fallas**. Pendiente: mapas de calor por ciclo dentro del borrador del MPA.

### 2026-09-30 — V36: fase 5 reordenada; mapas de calor dibujados en el borrador del MPA (auditoría, lote 3)

- `V36__fase_5_reordenada.sql`: la 5.1 (programa) pasa a **5.3 Planificación detallada**, orden 12; la 5.2 se llama
  **Memorando de Planificación de Auditoría General (MPA)**; se inserta **5.1 Asuntos clave de auditoría** (orden 10)
  en todos los proyectos; los TERMINADO pasan a EN_PROCESO. `FaseCatalogo` tiene 12 sub-fases.
- `ProcedimientoService.CODIGO_FASE = "5.3"`; el borrador lo lee por esa constante. Los endpoints del MPA no miran el
  código, así que no cambiaron. La advertencia del MPA sigue listando las anteriores por orden (la 5.1 nueva entra).
- Borrador: sección 7 «Planificación detallada: programa de auditoría». La sección 6 dibuja los mapas de calor como
  tablas 5×5 coloreadas por banda del inherente: general, uno por ciclo y «Sin ciclo asignado» si hay mezcla. El
  anexo de imágenes subidas se imprime solo si hay alguna.
- Tests nuevos: `unProyectoNuevoTieneLasDoceSubFasesConLaFase5Reordenada`, `soloExisteEnLaSubFase53` (antes 51),
  `elBorradorDibujaUnMapaDeCalorPorCiclo`.

Suite completa en verde.

### 2026-09-30 — V37: rol SOCIO y tres firmas (auditoría, lote 4)

- `V37__socio_y_tres_firmas.sql`: `SOCIO` en `proyecto_miembro.rol`; `REVISADO` en `fase.estado`; columnas
  `aprobado_por/en` y `observado_por/en`. Lo ya aprobado queda con `aprobado_por = revisado_por`; lo observado mueve
  quién observó a `observado_*`.
- `FaseService` reescrito: preparar (cualquier miembro), `revisar` (PREPARADO → REVISADO, revisor),
  `deshacerRevision` (REVISADO → PREPARADO, revisor, historial `retirada`), aprobar (REVISADO → APROBADO, socio),
  observar (PREPARADO/REVISADO, revisor o socio), retirar (cualquier miembro). Notificaciones al que tiene que actuar,
  nunca al que hizo la acción. `validarNoAprobada` bloquea también REVISADO.
- `FaseResponse` trae las cuatro firmas con nombre; `FaseHistorialResponse` trae `usuarioNombre`.
- `RolProyecto.esSocio()` y `esDireccion()` (revisores + socio); `ProyectoSecurity.esSocio*`, `esDireccion*`.
  Dirección: observar, recordatorio, evaluaciones, cambiar rol, borrar el proyecto.
- `ProyectoListItemResponse.faltaSocio/faltaRevisor` (listado y panel).
- `validarBalanceMinimo` ya no exige un operativo (cualquiera elabora); sí un revisor.
- Tests nuevos: `cadaFirmaEsDeSuRol`, `aprobarSinRevisarDevuelve409`, `quienElaboroPuedeRevisar…`,
  `deshacerLaRevisionLaDevuelveAPreparado`, `elSocioObservaUnaFaseRevisada`, `revisarAvisaAlSocio`,
  `elListadoAvisaSiFaltaElSocioOElRevisor`, y en riesgos, que revisada ya bloquea.

Suite: **493 tests, 0 fallas**.

### 2026-09-30 — V38: versiones de las evidencias (auditoría, lote 5)

- `V38__evidencia_versiones.sql`: `evidencia.version`, `anterior_id`, `reemplazada_en`, e índice único parcial
  `uq_evidencia_sucesora` (una sola sucesora vigente por versión: dos subidas simultáneas no parten el historial).
- `POST /evidencias/{id}/versiones` (cualquier miembro): la nueva hereda fase, contexto, ciclo y descripción (salvo
  que se mande otra) y reemplaza a la vigente. Avisa a quien subió la anterior; `@Auditable EVIDENCIA_NUEVA_VERSION`.
  409 `VersionEvidenciaException` («Versión no disponible») si ya estaba reemplazada, si el contexto no admite
  versiones (`POBLACION_MUESTREO`, `MPA_BORRADOR`, `MPA_FINAL`) o si choca con otra subida simultánea.
- `GET /evidencias/{id}/versiones`: de la vigente a la original.
- `buscar` lista solo las vigentes (también para los anexos del MPA y los cuestionarios que lee la IA).
- Borrar: la vigente; si tenía anterior, la anterior vuelve a ser vigente. Una reemplazada no se borra (409).
- Tests: `otroMiembroSubeUnaVersionNuevaYLaAnteriorQuedaEnElHistorial`, `noSeSubeUnaVersionSobreUnaYaReemplazada`,
  `borrarLaVersionVigenteDevuelveLaAnterior`, `unAjenoNoSubeVersiones`.

Suite: **497 tests, 0 fallas**.

### 2026-09-30 — V39: muestreo aleatorio simple con semilla, como IDEA (auditoría, lote 6)

**Por qué.** Auditoría mandó los pasos de CaseWare IDEA para repetir un *Random Record Sampling* (mismo número de
registros, misma semilla, registro inicial y final por defecto, sin duplicados) y confirmó: *«No hay cálculos por
detrás. Es selección randómica. El haber insertado la selección previa de "ítems específicos" es ideal, siempre que
esos mismos "ítems" no vuelvan a ser tomados en cuenta en la muestra.»* Se **reemplazó la MUS de la NIA 530** de
`V26`/`V27` por un muestreo aleatorio simple de registros. También pidieron varios muestreos (uno por población),
importar sin saldo obligatorio y las observaciones como documento descargable.

`V39__muestreo_aleatorio_simple.sql`:

- **Varios muestreos por fase**: se suelta `muestreo_fase_id_key`, índice `idx_muestreo_fase`, `nombre NOT NULL`
  (rellenado desde la cuenta examinada, la población o «Muestreo 1») y `creado_en`.
- **Fuera la MUS**: `materialidad_ejecucion`, `incorreccion_esperada`, `riesgo_incorreccion_material`,
  `otros_procedimientos_sustantivos`, `arranque_aleatorio`.
- **Los parámetros del sorteo**: `tamano_muestra` (>0), `semilla` (≥0), `registro_desde`/`registro_hasta` (>0),
  `permitir_duplicados` (false), `ejecutado_en`.
- `poblacion_elemento.posicion`: el número de registro 1..N en el orden del Excel (rellenado con `row_number()` por
  `numero_fila, id`), único por muestreo. `muestreo_elemento` gana `posicion` y `codigo`.
- `DELETE FROM muestreo_elemento`: las muestras MUS no se pueden reproducir con el algoritmo nuevo. **Las poblaciones
  y las partidas específicas marcadas se conservan.**

Código:

- `SorteoAleatorio`: `java.util.Random(semilla)` —algoritmo fijado por la especificación de Java, el mismo en
  cualquier JVM—, Fisher–Yates parcial sin duplicados y extracciones independientes con duplicados; resultado ordenado
  por número de registro. `nuevaSemilla()` entre 1 y 2.147.483.647. Un test fija la secuencia exacta
  (`sortear(5, 12345, false) == [12, 52, 56, 96, 98]` sobre 100 registros): si alguien cambiara el algoritmo, las
  muestras ya documentadas en papeles de trabajo dejarían de reproducirse, y ese test lo avisa.
- **La semilla reproduce dentro de SAD-UCB, no en IDEA** (otro generador). Lo que se pidió —misma población, misma
  semilla, misma muestra— se cumple.
- `MuestreoService.ejecutar`: elegibles = registros del rango que **no** son partida específica. Sin semilla, se
  genera una y se guarda. 400 «Configuración de muestreo inválida» sin población, sin tamaño, con el rango pasado del
  último registro, o pidiendo más registros de los que pueden salir sin duplicados.
- **Qué deja sin efecto el sorteo** (`olvidarSorteo`, que conserva la semilla): cambiar un parámetro, las partidas
  específicas o la población (que además limpia el rango). Editar la ficha o el nombre, no.
- `PoblacionExcelParser`: `colSaldo` opcional; un saldo vacío se importa como `null` en vez de omitir la fila. Hace
  falta al menos una columna.
- `ObservacionesPoblacion` reemplaza a `RevisionAritmeticaPoblacion`: saldo ≥ materialidad de desempeño de 4.1
  (redondeada o calculada), sin saldo, negativos, en cero, códigos repetidos; importes sin centavos como recuento.
  `comoTexto` arma el `.txt` con cada registro listado, en Bs o US$ según el proyecto.
- Endpoints nuevos (contrato completo en `GUIA_FRONTEND.md` del frontend, sub-fase 4.2): `GET/POST
  /fases/{id}/muestreos`, `POST /fases/{id}/muestreos/vista-previa`, `GET/PUT/DELETE /muestreos/{id}`, `POST/GET
  /muestreos/{id}/poblacion`, `POST /muestreos/{id}/partidas-especificas`, `GET /muestreos/{id}/observaciones` y
  `/observaciones.txt`, `POST /muestreos/{id}/ejecutar`, `GET /muestreos/{id}/resultado`. Permiso:
  `ProyectoSecurity.esMiembroDeMuestreo`. Ya no existen `/fases/{id}/muestreo/*`, `/revision` ni `/confirmar`.
- Borrados: `ModeloMuestreoMum`, `RevisionAritmeticaPoblacion`, `RiesgoIncorreccionMaterial`, `CalculoMuestreoDto`,
  `EjecucionMuestreoDto`, `CandidatoRevisionDto`, `RevisionPoblacionDto`, `FilaOmitidaDto` y sus tests.
- IA: `ContextoDelProyecto` manda la lista `muestreos` (el servicio de IA la une en «MUESTREOS YA DISEÑADOS (4.2)»).
- **Alcance**: solo planificación. Evaluar los resultados de la muestra (NIA 530 §14–15) es ejecución y queda fuera.

Tests: `MuestreoControllerTest` reescrito (misma semilla → misma muestra, partidas específicas fuera del sorteo,
rango, duplicados, qué invalida el sorteo, varios muestreos, `.txt`, 403, 409 por versión), `SorteoAleatorioTest` y
`ObservacionesPoblacionTest` nuevos.

Suite: **455 tests, 0 fallas** (bajan de 497: se fueron `ModeloMuestreoMumTest` y `RevisionAritmeticaPoblacionTest`
con sus casos parametrizados, y los de la MUS en `MuestreoControllerTest`). Servicio de IA: 105. Ensayo del frontend
contra este backend: 135/135.

### 2026-09-30 — V40: Continuar con Google (OpenID Connect)

Pedido del autor. Decisiones: **sin límite de dominio** (se quiere ofrecer el sistema fuera de la UCB; configurable con
`SAD_UCB_GOOGLE_DOMINIOS_PERMITIDOS`) y **preguntar antes de crear una cuenta**.

- `V40__login_con_google.sql`: `usuario.google_sub` (único), `password_hash` opcional, y
  `chk_usuario_forma_de_entrar` (contraseña o Google: la base no admite una cuenta sin forma de entrar).
- Dependencia `spring-security-oauth2-jose`, solo para verificar el ID token: `VerificadorGoogle` usa un
  `NimbusJwtDecoder` sobre el JWKS de Google (con caché y timeouts) y valida emisor (`accounts.google.com`, con o sin
  `https://`), **audiencia = Client ID**, vencimiento y `email_verified`. Token malo → 401; no poder bajar las claves →
  503. Se crea al primer uso: sin Client ID no hay red ni nada que configurar.
- `AuthService`: `loginConGoogle` (por `sub`; si no, por correo y vinculando solo si `IdentidadGoogle.correoAutoritativo()`
  —Gmail o claim `hd`—; si no hay cuenta, `CuentaGoogleNoRegistradaException` → 404 con `email` y `nombre`),
  `registrarConGoogle` (idempotente: si la cuenta ya está, entra), `definirPassword` (confirmación de Google de la misma
  cuenta y de menos de 10 minutos; no sube `tokenGeneracion`). `login` trata la cuenta sin contraseña como contraseña
  equivocada; `cambiarPassword` responde 409 «Cuenta sin contraseña».
- `UsuarioResponse` suma `tienePassword` y `vinculadoConGoogle`. `AuditoriaService.registrarComo` para registrar sin
  sesión: `USUARIO_GOOGLE_VINCULADO`. `uq_usuario_google_sub` se responde como el email duplicado (409).
- Configuración: `sad-ucb.google.client-id` (`SAD_UCB_GOOGLE_CLIENT_ID`; vacío → 503; en `dev`, el del proyecto
  `sad-ucb`, que es público), `dominios-permitidos`, `jwks-uri` (solo para los tests). El JSON de credenciales de la
  consola, con el *client secret* que no se usa, está fuera del repo y `.gitignore` lo ignora.
- Tests: `GoogleAuthTest` (19) contra `GoogleFalso`, un servidor que publica un JWKS propio y firma ID tokens: cuenta
  nueva → 404 sin crear nada; registro, idempotencia y nombre por defecto; vinculación con Gmail y con Workspace; 409 con
  un correo que no es de Google y con otra cuenta de Google; 401 por audiencia ajena, firma ajena, vencido, emisor ajeno,
  correo sin verificar y basura; cuenta desactivada; sin contraseña no entra con contraseña; definir contraseña (y sus
  401/409); el `CHECK` de la base. Más `GooglePropertiesTest` (3) y el 503 sin Client ID en `AuthControllerTest`.

Suite: **478 tests, 0 fallas**. Contra el backend de desarrollo: V40 aplicada, `/auth/google` responde, ensayo del
frontend 135/135. **Falta probar el ingreso real con una cuenta de Google** (el proyecto de Google está en público
Interno: solo cuentas de ucb.edu.bo hasta pasarlo a Externo).

### 2026-09-30 — V41: estado EN_PROCESO de las sub-fases

Pedido del autor: guardar sin marcar «Preparado» dejaba la sub-fase en «Por iniciar».

- `V41__fase_en_proceso.sql`: `EN_PROCESO` en `fase_estado_check`; las sub-fases `NULL` con contenido (una fila en
  cualquiera de las tablas de contenido, o un archivo vigente) pasan a `EN_PROCESO`, sin historial (no se sabe quién),
  y los proyectos `POR_INICIAR` con alguna sub-fase empezada pasan a `EN_PROCESO`. En la base de desarrollo: 100.
- `FaseService.registrarEdicion(faseId)`: valida como `validarNoAprobada` y, si la sub-fase estaba en `NULL`, la pasa a
  `EN_PROCESO`, escribe en el historial quién la empezó (lo saca de la sesión) y recalcula el estado del proyecto. Va en
  la transacción del guardado: si el guardado falla, no cambia nada. **Reemplaza a `validarNoAprobada` en las 21
  escrituras de contenido** (formularios, riesgos, muestreos, procedimientos, evidencias); las dos sugerencias de IA
  siguen con `validarNoAprobada`, porque no guardan nada. `OBSERVADO` no cambia al guardar.
- Transiciones: se prepara desde `NULL`, `EN_PROCESO` u `OBSERVADO`; `retirar` sin observación vuelve a `EN_PROCESO`
  (antes a `NULL`). El recordatorio cuenta `EN_PROCESO`. `MpaService` se bloquea solo desde `PREPARADO` (con la regla
  vieja, «distinto de NULL y de OBSERVADO», `EN_PROCESO` lo habría bloqueado).
- Tests (`FaseControllerTest`): el primer guardado la pasa a `EN_PROCESO` con historial y el proyecto también; guardar
  otra vez no repite la entrada; desde `EN_PROCESO` se prepara; una observada sigue observada; un guardado rechazado
  (fechas de 2.2 al revés) no la deja en proceso; el recordatorio la cuenta. Los dos de `retirar` se actualizaron.

Suite: **483 tests, 0 fallas**. Contra el backend de desarrollo: V41 aplicada; ensayo del frontend 136/136.

### 2026-09-30 — El SOCIO también revisa

Pedido del autor. Sin migración.

- `RolProyecto.puedeRevisar()` = revisor o socio; `ProyectoSecurity.puedeRevisarFase` reemplaza a `esRevisorDeFase` en
  `revisar` y `deshacer-revision` (y `puedeRevisar` a `esRevisor`, que quedó sin uso).
- «Espera tu revisión» (al preparar y al retirar): a los revisores de oficio; **si el proyecto no tiene ninguno, al
  socio**, que es entonces quien revisa (`FaseService.quienesRevisan`).
- `validarBalanceMinimo`: protege al último que **puede revisar** (gerente, supervisor o socio). Con un socio, el único
  gerente se puede ir; el socio queda protegido si es el único. Mensaje: «…sin ningún miembro con rol gerente,
  supervisor o socio».
- El socio puede revisar y aprobar la misma sub-fase: las dos firmas quedan a su nombre (mismo criterio que elaborar y
  revisar, decisión del autor).
- Tests: `elSocioRevisaYPuedeAprobarLoQueReviso`, `sinGerenteNiSupervisorElAvisoDeRevisionLeLlegaAlSocio`,
  `elSocioCuentaParaQueSiempreHayaQuienRevise`; `cadaFirmaEsDeSuRol` ya no exige el 403 del socio.

Suite: **486 tests, 0 fallas**. Ensayo del frontend 138/138.

### 2026-09-30 — `GET /muestreos/{id}/resultado.xlsx`, y el `produces` que rompía las descargas

- `ResultadoMuestreoExcel` (Apache POI): tres hojas —**Muestra**, **Ficha de la prueba**, **Población**— con la identidad
  visual de la U.C.B. del borrador del MPA. Saldos numéricos con formato `#,##0.00`; totales como `SUM` con el valor ya
  calculado (`evaluateFormulaCell`, para los visores que no recalculan); semilla como texto (Excel guarda 15 cifras y la
  semilla puede tener 16); fechas en hora de La Paz; filas de la muestra resaltadas en la hoja de población; filtros,
  paneles inmovilizados e impresión horizontal a una página de ancho. `MuestreoService.resultadoExcel` le pasa el proyecto
  y las firmas de la 4.2 (`FaseService.obtener`). 409 `SinSorteoException` («Sin sorteo») sin sorteo vigente.
- **El endpoint de `/observaciones.txt` tenía `produces = "text/plain"`**: con `Accept: application/json` —el que manda el
  cliente del frontend— respondía **500**. Se quitó (el tipo ya lo fija el `ResponseEntity`) y el `.xlsx` nace sin él.
- Tests: `ResultadoMuestreoExcelTest` (semilla de 16 cifras como texto, duplicados «Sorteado (2 veces)», saldo vacío y
  total, encabezado con proyecto y firmas) y en `MuestreoControllerTest` la descarga real abierta con POI, el 409 y las
  observaciones pedidas con `Accept: application/json`.

Suite: **492 tests, 0 fallas**. Ensayo 139/139.

### 2026-10-01 — V42: poblaciones de cualquier tipo en el muestreo

Probado con inventarios, facturas, activos fijos, nóminas, contratos y reportes contables: o se rechazaban enteros
por un detalle, o se importaban mal sin avisar.

- `V42__poblacion_columnas_originales.sql`: `muestreo.columnas_poblacion` y `mapeo_poblacion` (JSONB),
  `poblacion_elemento.datos` (JSONB, la fila completa), y `numero_fila`/`numero_registro` a BIGINT.
- `PoblacionExcelParser`: fila completa y nombres de columnas; enteros largos en formato General completos; número de
  registro `Long` sin cortes silenciosos; filas «total»/«subtotal» con rótulo saltadas y avisadas
  (`esFilaDeTotal`: si alguna columna identifica al registro, no es un total); código/descripción largos recortados
  con aviso; celdas combinadas hacia abajo completadas salvo en el importe; filas ocultas avisadas.
- `MontoExcel`: «US$», «USD», «$us», «BOB», y «-» solo = cero.
- `PoblacionElementoLotes`: INSERT por lotes de 1.000 (JDBC) y DELETE masivo: 50.000 registros de 52 s a 8 s.
- `EtiquetasPoblacion` en la población y el resultado; `datos` en cada registro (los de la muestra, por posición).
- `ObservacionesPoblacion.Columnas`: títulos con el nombre del importe; sin importe, sin reglas de monto.
- `ResultadoMuestreoExcel`: las hojas «Muestra» y «Población» con las columnas del Excel (enteros con formato «0»
  para que un NIT no salga en notación científica); total sobre la columna del importe, si la hay.
- Tests: `PoblacionExcelParserCompatibilidadTest` (8), casos nuevos en `MontoExcelTest`, y en `MuestreoControllerTest`
  inventario con columnas y nombres, sin importe y filas idénticas. Actualizados el de descripción larga (ahora
  recorta) y los que leían el Excel por posición.

Suite: **505 tests, 0 fallas**. Ensayo 139/139.

### 2026-10-01 — Población del muestreo desde un CSV

- `CsvComoExcel`: convierte el CSV en un .xlsx en memoria (una hoja «CSV»), y todo lo demás (vista previa, mapeo, filas
  de total, montos, observaciones) sigue igual. Separador detectado (`;`, `,`, tabulación) por frecuencia pareja en las
  primeras 20 líneas; UTF-8 (con o sin BOM) o, si no decodifica, Windows-1252; comillas RFC 4180. Un campo se guarda
  como número solo si es claramente un monto (`MontoExcel`); quedan como texto los códigos con ceros adelante, los de
  cuenta («1.1.01», por `agrupacionValida`) y los de más de 15 cifras.
- `MuestreoService.leerPoblacion`: ZIP pasa como .xlsx; OLE2, el error del .xls de siempre; texto, convertido, y la
  evidencia guarda el CSV original con `text/csv`; cualquier otra cosa, 400 «El archivo no es un Excel (.xlsx o .xlsm)
  ni un CSV.».
- `application.yaml`: `text/csv` entre los tipos de evidencia permitidos (si no, guardar el original daba 400).
- Tests: `CsvComoExcelTest`; en `MuestreoControllerTest`, el que rechazaba un CSV disfrazado ahora lo acepta, y se suman
  un CSV de sistema contable en Windows-1252 (tildes, comillas con `;`, «-») y un binario que no es ni Excel ni CSV.

Suite: **512 tests, 0 fallas**.

### 2026-10-01 — Revisión de entradas: path traversal y casos imposibles

Se probaron ~90 casos que por contexto no deberían ser posibles. Lo que se corrigió:

- **Path traversal al subir archivos (seguridad).** La ruta del objeto se armaba con `getOriginalFilename()` tal cual
  (`proyecto/%d/fase/%s/%s-%s`) y `LocalFileStorageService.resolver` normalizaba sin comprobar la base: un nombre con
  `../` escribía fuera de la carpeta de la sub-fase y, con suficientes, fuera del almacenamiento. Cualquier miembro de
  un proyecto podía hacerlo, y el registro es abierto. Ahora `NombreArchivoSeguro.limpiar` deja solo el último
  segmento (barras de los dos tipos), quita caracteres de control y recorta a 200 conservando la extensión (un nombre
  de 400 daba 500 por la columna); se usa en evidencias y diccionario. Y `resolver` rechaza cualquier ruta fuera de la
  base, como segunda barrera.
- `POST /evidencias` rechaza `POBLACION_MUESTREO`, `MPA_BORRADOR` y `MPA_FINAL` (los de `SIN_VERSIONES`): tienen su
  propio endpoint. Antes se podía colgar un «MPA final» en la 1.1. `MpaControllerTest.prepararBloqueaLaVersionFinal`
  esperaba 409 por esa vía; ahora es 400 siempre.
- Topes de columna que daban 500: `horasPresupuestadas` (`NUMERIC(8,2)`), `presupuesto` de 2.2 (`NUMERIC(12,2)`,
  además ≥ 0: aceptaba negativos), `saldo` de materialidad específica (`NUMERIC(16,2)`), nombre de ciclo (150) y su
  descripción (5000).
- Un muestreo solo en la 4.2 y un riesgo solo en la 4.3 (se podían crear en cualquier sub-fase).
- `filaHeader < 1`: 400 (antes importaba).
- Alta de proyecto con el mismo miembro dos veces: 400 (antes 500 por la clave única).
- Evaluaciones: el evaluado tiene que ser miembro del proyecto, y no puede ser quien evalúa.

Tests: `ValidacionDeEntradasTest` (13) y `NombreArchivoSeguroTest` (5).

Decisiones que quedan para el autor (no se tocaron):
- Textos **sin tope en el backend**: descripción, estrategia y comentarios de un riesgo, y los cinco campos de un
  hallazgo aceptan 100.000 caracteres o más. El frontend los corta en 5000; el backend no (sí lo hace en las fases 1
  y 2 desde el 2026-09-21).
- Un hallazgo totalmente vacío se puede crear por API (la pantalla lo impide; está documentado como deliberado).
- 4.1 por API: rango PIE con el mínimo mayor que el máximo, y una materialidad de desempeño mayor que la global. La
  pantalla no deja armar ninguno de los dos.
- Fechas absurdas: un proyecto del año 0001 o que termina en 9999. Ni el backend ni el calendario ponen techo.
- Dos ciclos que solo difieren en mayúsculas o espacios («Compras» y «compras ») conviven; el mismo nombre exacto sí
  se rechaza.
- El contenido de un archivo no se compara con su tipo: un ejecutable declarado como PDF, o HTML declarado como PNG, se
  aceptan. El riesgo es bajo (las descargas llevan `X-Content-Type-Options: nosniff` y se bajan como Blob), pero se
  podría verificar la firma de los primeros bytes.
- La misma cuenta en dos materialidades específicas, el mismo competidor dos veces o la misma aserción repetida se
  aceptan.

Suite: **530 tests, 0 fallas**.

### 2026-10-01 — Revisión de entradas: decisiones del autor aplicadas

Decisiones del autor sobre la lista de pendientes de la revisión de entradas:
- **Tope de 5000 en el backend** para los textos libres que no lo tenían: descripción, estrategia y comentarios de un
  riesgo, los cinco campos de un hallazgo, el comentario de una evaluación y el de una observación (`@Size` con
  `Limites.MAX_TEXTO_LARGO`). El comentario de «Observado» tampoco tenía tope en la pantalla: ahora sí.
- **Fechas razonables** (`FechasRazonables` en el backend, `PISO_FECHAS`/`techoFechas`/`DURACION_MAXIMA_ANIOS` en
  `lib/fecha`): ninguna fecha antes del 01/01/2000 ni más de 10 años después de hoy, y un rango —el encargo, el
  trabajo de campo— dura como mucho 5 años. Se aplica al alta y la edición del proyecto y a las cinco fechas de 2.2.
  Los calendarios lo muestran (`topesDeRango`) y los esquemas lo validan. Los números son una propuesta, fáciles de
  cambiar: están en un solo lugar por lado.
- **Ciclos con el mismo nombre sin importar mayúsculas, tildes ni espacios** («Compras», «compras », «Cómpras»):
  `NombreComparable` en el backend (409 que nombra al ciclo existente, también al renombrar) y `nombreComparable` /
  `cicloConElMismoNombre` en `lib/ciclos`, que avisa antes de enviar. El nombre se guarda sin espacios de más.
  Renombrar un ciclo a una variante de sí mismo está permitido.
- **Valores fuera de los rangos PIE: se quedan como están**, a propósito: puede haber casos en que se prefiera otro
  criterio. Lo mismo la materialidad de desempeño respecto de la global.

Tests: `ValidacionDeEntradasTest` suma 6 (textos con tope, piso, techo, duración del encargo y del trabajo de campo, y
ciclos repetidos con sus variantes). Suite: **536 tests, 0 fallas**.

### 2026-10-01 — V43: enfoque de la auditoría y justificación del nivel (observaciones del Dr. Mendoza, B1)

Primer bloque del plan de las observaciones del Dr. Mendoza (el plan completo está en el `NEXT_STEPS.md` del
frontend).

- `V43__enfoque_y_justificacion_del_nivel.sql`: `alcance_objetivo.enfoque_auditoria` y `riesgo.justificacion_nivel`,
  los dos `TEXT`, con `@Size(max = MAX_TEXTO_LARGO)` en el request.
- 2.1: `enfoqueAuditoria` en request y response; el borrador del MPA lo imprime en la sección 2 y `ContextoDelProyecto`
  lo manda a la IA (`enfoque_auditoria`).
- 4.3: `justificacionNivel` en request y response; el borrador lo imprime bajo la matriz como «Justificación de la
  valoración» (`justificados`, que ahora comparte con `aceptadosDeIa`), sin agregar una columna a la tabla.
- La IA de riesgos devuelve `justificacion_nivel` (`HttpIaClient.leerSugerencias`; un servicio de IA viejo que no lo
  manda deja `null`), y `SugerenciasRiesgoResponse.Sugerencia` la expone como `justificacionNivel`, con los nombres
  restituidos.
- «Estrategia de control» pasa a «Estrategia de auditoría» solo en los textos: el campo y la columna
  (`estrategia_control`) no cambian.

Tests: `AlcanceControllerTest` y `RiesgoControllerTest` (+1 cada uno: se guarda, se edita y tiene tope),
`SugerenciaRiesgoIaTest` (la justificación del nivel vuelve con el nombre real) y `MpaControllerTest` (el borrador
imprime las dos). Suite: **538 tests, 0 fallas**.

### 2026-10-02 — V44: quién hizo la acción de cada notificación

Pedido del autor («que se pueda ver cuál es el usuario que hizo la acción presentada en una notificación»).

- `V44__notificacion_actor.sql`: `notificacion.actor_id` (`REFERENCES usuario ON DELETE SET NULL`).
- `NotificacionService.notificar` lo toma **del usuario de la sesión** (`SecurityContextHolder`), así que ninguno de
  los servicios que notifican cambió; lo que no viene de una petición queda sin autor. Las notificaciones anteriores
  quedan en `NULL`.
- `NotificacionResponse` suma `actorId` y `actorNombre`; `listarPropias` busca los nombres con una sola consulta por
  página (`findAllById`), no una por notificación.

Test: `FaseControllerTest.laNotificacionDiceQuienHizoLaAccion` (la de «espera tu aprobación» la firma el revisor).
Suite: **539 tests, 0 fallas**.

### 2026-10-02 — La población del muestreo: búsqueda, filtros y orden por cualquier columna (B6, V45)

Pedidos del autor («que sea más fácil moverse en la población, buscar por número de registro»; «el sorting y filtros
en la población importada») y el punto de B6 del Dr. Mendoza («filtrar y ordenar la población, resuelto en el
servidor: hay poblaciones de 50.000 registros»).

- `GET /muestreos/{id}/poblacion` suma `buscar` (código y descripción sin mayúsculas, y si es un número también la
  `posicion`), `soloPartidas`, `ordenarPor` + `direccion` (cualquier columna: `posicion`, `numero`, `codigo`,
  `cliente`, `saldo` o `c0`, `c1`… las del Excel) y `filtro` repetible `columna:modo:valor` (`ModoFiltroPoblacion`:
  `CONTIENE`, `EMPIEZA`, `NO_CONTIENE`, `IGUAL` en cualquier columna; `MAYOR`, `MAYOR_O_IGUAL`, `MENOR`,
  `MENOR_O_IGUAL` en las numéricas), combinados con Y, hasta 10. Lo que no tiene sentido da 400 con el motivo
  (`CampoInvalidoException`): una columna que no existe, un modo numérico en una de texto, un número que no lo es, un
  formato roto. Solo cambian la vista: el sorteo sigue usando la `posicion`.
- **`PoblacionConsulta`** (repositorio, `NamedParameterJdbcTemplate`): SQL armado a mano porque las columnas del Excel
  viven en el JSONB `datos` (`->`, `->>`, `jsonb_typeof`). **Nada de lo que escribe el usuario entra al texto del
  SQL**: valores, índices y patrones van como parámetros; solo se concatenan columnas reales de una lista fija
  (`FiltrosDePoblacion.columna`) y `ASC`/`DESC`. Texto con `LOWER(COALESCE(…, ''))` y `LIKE … ESCAPE '!'`
  (`escaparLike`: `%`, `_` y `!` literales); números con `CASE WHEN jsonb_typeof(…) = 'number' THEN CAST(…) END`
  —PostgreSQL no garantiza el orden de un `AND`, y sin el `CASE` podría intentar convertir un texto—; el orden por el
  valor JSONB (números como números, textos como textos) con las vacías al final en los dos sentidos.
- **V45** `muestreo.columnas_numericas_poblacion` (JSONB): cuáles columnas del Excel son numéricas —al menos un número
  y ningún otro valor—. Lo calcula la importación (`FiltrosDePoblacion.columnasNumericas`) y la migración lo completa
  para las poblaciones ya importadas con la misma regla (verificado también en la base de desarrollo: «Cantidad»,
  «Costo unitario» y «Valor total» de un inventario cargado antes salieron numéricas). La respuesta lo trae como
  `columnasNumericas`, junto a `partidasEspecificas` (cuántas hay guardadas en toda la población).
- Se quitaron la consulta paginada derivada que ya no se usaba y el `OrdenPoblacion` de la primera versión (que solo
  ordenaba por importe y no llegó a commitearse).

Tests: `FiltrosDePoblacionTest` (5, sin Spring) y en `MuestreoControllerTest` la búsqueda, los comodines literales,
solo partidas, el orden por cualquier columna con las vacías al final (JSONB y columna real), el orden según el tipo,
`columnasNumericas`, los filtros de texto y numéricos combinados (rango), los 400, y la migración V45 corrida otra vez
sobre una población ya importada. Suite: **553 tests, 0 fallas**.

### 2026-10-04 — Marcas de «Completo» en las fichas de texto (V46), y un 500 al volver a guardar la 2.2

Pedido del autor, del lado del frontend: las fichas 1.1, 1.2 y 2.1 se presentan por apartados (un campo o una lista
cada uno), y un apartado se da por completo **cuando lo marca una persona**, no cuando la pantalla lo deduce —deducirlo
dejaba borradores como «Completo» y era fácil olvidarse de volver—.

- **V46** `apartado_completo (fase_id, clave, huella, marcado_por, marcado_en)`, UNIQUE(fase_id, clave), en cascada con
  la fase. `huella` es un resumen del contenido del apartado al marcarlo, que calcula el frontend (FNV-1a): si después
  el contenido cambia, deja de coincidir y la pantalla lo vuelve a mostrar «En redacción», sin que el backend tenga que
  saber cómo se compone cada apartado. Para el backend es opaca (hexadecimal, hasta 64).
- `GET /fases/{id}/apartados` (las marcas, con `marcadoPorNombre`), `PUT /fases/{id}/apartados/{clave}` `{huella}`
  (marca o reemplaza la marca, con un upsert `ON CONFLICT` para que dos marcas a la vez no choquen) y `DELETE` (no
  falla si no estaba). Las claves válidas por sub-fase están en `ApartadosDeFicha` (los nombres de los campos de cada
  DTO); otra clave, o una sub-fase sin ficha, da 400. Marcar usa `registrarEdicion` (no en revisada o aprobada: 409;
  «Por iniciar» pasa a «En proceso»); desmarcar, `validarNoAprobada`. Miembros del proyecto; el administrador no
  miembro solo ve.
- **Defecto encontrado de paso: volver a guardar la 2.2 con los mismos entregables respondía 500.** El reemplazo de
  la lista borraba con el `deleteBy…` derivado de Spring Data y volvía a insertar, pero Hibernate ejecuta las
  inserciones **antes** que los borrados al hacer flush, y `tiempo_recurso_entregable` tiene
  UNIQUE(tiempo_recurso_id, tipo_entregable). Ahora es un `DELETE` directo (`@Modifying`), como ya hacía la población
  del muestreo por la misma razón. Las demás listas que se reemplazan (sucursales, competidores, equipo, materialidades
  específicas) no tienen restricción única y no fallaban. Salió al cargar dos veces el proyecto de prueba de las
  auditorías del frontend: ningún test guardaba dos veces con entregables.

Tests: `ApartadoControllerTest` (9: marca con quién y cuándo, reemplazo, desmarcar, claves de otra sub-fase, huella
inválida, «En proceso», revisada 409, no miembro 403, administrador solo lee) y en `AlcanceControllerTest` la
regresión de la 2.2, que falló antes del arreglo. Suite: **563 tests, 0 fallos**.
