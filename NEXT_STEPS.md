# NEXT_STEPS — Estado del desarrollo del backend SAD-UCB

> **Propósito de este archivo.** Claude Code no recuerda sesiones anteriores. Este archivo es la memoria del proyecto entre sesiones: qué está hecho, qué sigue, y qué decisiones se tomaron sobre la marcha.
>
> **Actualízalo al final de cada sesión de trabajo**, antes de cerrar VS Code. Cuesta dos minutos y evita perder media hora reconstruyendo contexto la próxima vez.

---

## Estado actual

**Última actualización:** 3 de septiembre de 2026
**Sprint activo:** Sprint 8 — Hardening, parte sin GCP (`Dockerfile` + CI + CORS) completada y confirmada en GitHub Actions; despliegue real a Cloud Run/GCS bloqueado hasta que exista la cuenta de GCP
**Mientras tanto:** desarrollo del frontend contra el backend actual (decisión del usuario, 2026-09-01) — puente de contexto en `PARA_FRONTEND_CLAUDE.md` (raíz de este repo) y `sad-ucb-frontend` ya creado como repo aparte
**Ojo:** todo el código está commiteado (`054eca4` "Porcentaje de progreso" trae el fix del doble `getBytes()`, el cierre de la pregunta obsoleta de `HANDOFF.md` §14, el Progreso % real y el guard de balance de roles — todo junto). Quedan dos archivos nuevos sin commitear: `README.md` y `GUIA_ENDPOINTS_FRONTEND.md` (ver "Notas de la última sesión"). Deuda técnica de código: **completamente cerrada**, no queda nada pendiente que no dependa de IA/GCP o de los tutores. Los mockups viven en un canvas de diseño publicado aparte (no hay archivo local en este repo). `mvnw` ya quedó con el bit ejecutable commiteado en git (`1483cef`) — cerrado.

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

---

## Deuda técnica y pendientes

Anota aquí lo que se dejó a medias para no olvidarlo.

- [x] ~~Validar todo el `pom.xml` contra Maven Central~~ — resuelto 2026-08-31: las 5 dependencias con versión fijada a mano (`springdoc-openapi-starter-webmvc-ui:3.1.0`, `jjwt-*:0.12.6`, `google-cloud-storage:2.42.0`, `poi-ooxml:5.4.0`, `caffeine:3.1.8`) existen y son resolubles — confirmado contra `repo1.maven.org/.../maven-metadata.xml` de cada una. El resto no tiene versión propia (la gestiona el BOM de `spring-boot-starter-parent:4.1.0`). Gaps frente a la última versión real: springdoc al día; jjwt/poi/caffeine un minor atrás; `google-cloud-storage` bastante atrás (2.42.0 vs 2.72.0, pero nunca se probó contra un bucket real, ver el ítem de deuda técnica de GCS). Decisión: no actualizar sin una razón concreta — todo funciona y está probado con las versiones actuales, y subir de versión cerca del deadline es riesgo sin beneficio claro
- [x] ~~Definir la escala de nota en `evaluacion`~~ — resuelto 2026-08-28 (escala 0-100) e implementado en el Sprint 7A: migración `V5` amplía `nota` a `NUMERIC(5,2)` y agrega el `CHECK`
- [x] ~~Confirmar con el Dr. Mendoza la fórmula del intervalo de muestreo~~ — resuelto 2026-08-26 analizando tres Excel reales de la cátedra (dos casos prácticos de MUM + un ejemplo de ranking aleatorio); ver detalle en la sección del Sprint 6 arriba
- [x] ~~Confirmar la regla de redondeo de la materialidad~~ — resuelto 2026-08-25 analizando el Excel real del usuario: no es una fórmula, es entrada manual del auditor (ver tabla de decisiones)
- [ ] Definir cómo se paga/factura la API de Gemini antes del sprint final de IA (Google Cloud, pero el método de pago todavía no está resuelto)
- [x] ~~Definir cómo se calcula el "Progreso %" de cada fase padre~~ — resuelto 2026-09-03: pasó de `% de sub-fases APROBADO` a `% de sub-fases con estado != null` (ya pasaron por PREPARADO al menos una vez) — el mockup mostraba 100% junto a "En revisión", imposible si midiera aprobación. Ver `HANDOFF.md` §14.3 y la tabla de decisiones
- [x] ~~Límites de miembros por proyecto~~ — resuelto 2026-09-03: sin máximo, sin mínimo en la creación (para no chocar con crear-solo-e-invitar-después), pero guard nuevo (`BalanceMinimoRolException`) que no deja quitar/degradar al último revisor o al último operativo de un proyecto que ya llegó a tener ambos. Ver `HANDOFF.md` §14.9
- [x] ~~Confirmar si un revisor puede "desaprobar" una fase ya aprobada~~ — resuelto por decisión del usuario en Sprint 3: `APROBADO` es terminal, sin endpoint de desaprobar
- [x] ~~El desbloqueo secuencial de fases fue eliminado por pedido del usuario (Sprint 3) — esto contradice `HANDOFF.md` §6 regla 5 y probablemente valga la pena mencionarlo explícitamente en la documentación de tesis como una decisión de diseño post-defensa, no un error~~ — cerrado 2026-09-03: no era deuda técnica de código (el backend ya implementa esto bien y ya está documentado como desviación deliberada en `HANDOFF.md` §6 regla 5). Quedaba solo el recordatorio de mencionarlo en el documento de tesis — a cargo del usuario, no del código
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
- [x] ~~Filtro opcional `faseId` en `GET /proyectos/{id}/evidencias`~~ — resuelto 2026-09-04, a pedido del frontend (`sad-ucb-frontend`): el bloque "Documentos de respaldo" (`contexto=OTRO`) vive en las 11 sub-fases, y sin este filtro el listado por proyecto devolvía todos los `OTRO` mezclados — el frontend recortaba en memoria (`soloDeLaFase` en `src/api/evidencias.ts`). Se agregó como tercer filtro opcional (junto a `contexto` y `cicloId`) en `EvidenciaRepository.buscar`, `EvidenciaService.listarPorProyecto` y `EvidenciaController`, sin validar que la fase pertenezca al proyecto del path (un `faseId` ajeno devuelve lista vacía, no error — el control de acceso real sigue siendo `esMiembro` del `@PreAuthorize`). Detalle completo en la nota de sesión de abajo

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
