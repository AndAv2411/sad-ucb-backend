# NEXT_STEPS — Estado del desarrollo del backend SAD-UCB

> **Propósito de este archivo.** Claude Code no recuerda sesiones anteriores. Este archivo es la memoria del proyecto entre sesiones: qué está hecho, qué sigue, y qué decisiones se tomaron sobre la marcha.
>
> **Actualízalo al final de cada sesión de trabajo**, antes de cerrar VS Code. Cuesta dos minutos y evita perder media hora reconstruyendo contexto la próxima vez.

---

## Estado actual

**Última actualización:** 26 de agosto de 2026
**Sprint activo:** Sprint 5 — Materialidad y matriz de riesgos (sin IA)
**Estado:** completado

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

### En curso

Nada todavía. Siguiente paso: Sprint 5 — Materialidad y riesgos (matriz de riesgos, mapa de calor, primera integración con el servicio de IA).

---

## Próximo sprint: Sprint 6 — Muestreo de auditoría (sin IA)

**Objetivo:** el flujo completo de muestreo de la fase 4.2 (carga de población vía Excel, configuración, ejecución, resultado, confirmación) — sin los candidatos sugeridos por IA (mismo resecuenciamiento del 2026-08-25 que ya sacó la IA del Sprint 5). Ver `HANDOFF.md` §10 ("Muestreo") y §14 punto 1 (fórmula del intervalo de muestreo, todavía sin confirmar con el Dr. Mendoza — bloquea el cálculo real, no solo la IA).

### Punto abierto a resolver antes de planificar

- [ ] Confirmar con el Dr. Mendoza la fórmula del intervalo de muestreo (`HANDOFF.md` §14.1). A diferencia de la materialidad, acá no hay todavía un documento real (Excel/plantilla) que la resuelva por análisis directo — puede valer la pena preguntar primero si existe algo así antes de escalar al tutor.

### Prompt para la siguiente sesión

```
Lee HANDOFF.md y NEXT_STEPS.md en la raíz del proyecto.

Implementa el Sprint 6 (Muestreo de auditoría, SIN candidatos por IA — ver decisión de
resecuenciamiento del 2026-08-25 en NEXT_STEPS.md) según HANDOFF.md secciones 10 y 14.

Antes de programar el cálculo del muestreo, confirmame si ya se resolvió la fórmula del
intervalo de muestreo con el Dr. Mendoza, o si hay algún documento de referencia (como el
Excel que resolvió la materialidad en el Sprint 5) que la defina.

Muéstrame el plan antes de escribir código.
```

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
- [ ] Commit hecho: `feat: sprint 5 - materialidad, matriz de riesgos y mapa de calor` — **pendiente, a confirmar con el usuario**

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
- [ ] Commit hecho: `feat: sprint 3 - motor de flujo, historial y notificaciones` — **pendiente, a confirmar con el usuario**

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
| 6 | Muestreo completo (Excel, cálculo, resultado — candidatos por IA quedan afuera, ver nota) | Próximo |
| 7 | MPA (.docx), programas de auditoría, diccionario, hallazgos, evaluación | Pendiente |
| 8 | Hardening: tests, despliegue a Cloud Run, documentación | Pendiente |
| 9 (nuevo) | Sprint dedicado a IA: microservicio Python + Gemini API, ambos puntos del candado pedagógico (sugerencia de riesgos y candidatos de muestreo) conectados de una sola vez | Pendiente |

> **Decisión de resecuenciamiento (2026-08-25):** los dos puntos de integración con IA (`HANDOFF.md` §7) se sacan de los Sprints 5 y 6 y se agrupan en un sprint final dedicado, después del Sprint 8. Motivo: el usuario quiere llegar más rápido a un backend+frontend funcional sin IA para que el director (Dr. Javier Mendoza) pueda revisar el avance antes de invertir tiempo en la parte de IA. Además, el plan es usar **Gemini por API** (ya que el despliegue es en Google Cloud) en vez de un LLM propio, pero **el método de pago/facturación de esa API todavía no está definido** — otro motivo para no bloquear los sprints intermedios con esto. Ver fila correspondiente en "Decisiones tomadas" y en "Deuda técnica" más abajo.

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

---

## Deuda técnica y pendientes

Anota aquí lo que se dejó a medias para no olvidarlo.

- [ ] Validar todo el `pom.xml` contra Maven Central (las versiones de terceros fueron estimadas)
- [ ] Definir la escala de nota en `evaluacion` y agregar el CHECK constraint
- [ ] Confirmar con el Dr. Mendoza la fórmula del intervalo de muestreo (bloquea el Sprint 6 igual que antes — es el cálculo de la ejecución del muestreo, no depende de la IA)
- [x] ~~Confirmar la regla de redondeo de la materialidad~~ — resuelto 2026-08-25 analizando el Excel real del usuario: no es una fórmula, es entrada manual del auditor (ver tabla de decisiones)
- [ ] Definir cómo se paga/factura la API de Gemini antes del sprint final de IA (Google Cloud, pero el método de pago todavía no está resuelto)
- [ ] Definir cómo se calcula el "Progreso %" de cada fase padre — implementado como placeholder en Sprint 2 (`% de sub-fases APROBADO`), ver tabla de decisiones arriba
- [x] ~~Confirmar si un revisor puede "desaprobar" una fase ya aprobada~~ — resuelto por decisión del usuario en Sprint 3: `APROBADO` es terminal, sin endpoint de desaprobar
- [ ] El desbloqueo secuencial de fases fue eliminado por pedido del usuario (Sprint 3) — esto contradice `HANDOFF.md` §6 regla 5 y probablemente valga la pena mencionarlo explícitamente en la documentación de tesis como una decisión de diseño post-defensa, no un error
- [ ] No hay proyecto de GCP ni credenciales todavía — `GcsStorageService` existe pero nunca se probó contra un bucket real. Cuando exista el proyecto, cambiar `sad-ucb.storage.tipo=gcs` y probar de verdad las signed URLs (nunca se ejecutó ese código, solo se revisó)
- [ ] `riesgo` no tiene bloqueo optimista — dos ediciones concurrentes sobre el mismo riesgo se pisan silenciosamente (a diferencia de todo lo de Sprint 4). Aceptado como riesgo bajo por ahora (ver tabla de decisiones, 2026-08-26); si se vuelve un problema real, la solución es otra migración aditiva agregando `actualizado_en` a `riesgo` y un `@Version` igual al resto de las entidades de contenido
- [ ] El mapa de calor no tiene bandas de color definidas por ninguna norma ni documento — queda como decisión visual del frontend. Si el Dr. Mendoza pide una clasificación formal "bajo/moderado/alto" más adelante, es un cambio aislado del frontend, no del backend

Ver `HANDOFF.md` sección 14 para la lista completa de puntos abiertos con los tutores.

---

## Notas de la última sesión

_(Reemplaza esta sección al final de cada jornada de trabajo)_

**Sesiones 19-25 de agosto (resumen):** Sprints 0-4 completados y commiteados (`c700708`, `1548911`, `871fc56`, `193beeb`, `e3e43c5`), cada uno con su propia ronda de planificación y decisiones confirmadas (ver las secciones históricas de cada sprint arriba y la tabla de decisiones). El 25 de agosto, antes de arrancar el Sprint 5, se revisaron `HANDOFF.md`/`NEXT_STEPS.md` completos, se corrigieron dos puntos desactualizados de `HANDOFF.md` (§6 y §14), y se decidió resecuenciar el proyecto: los dos puntos de integración de IA se sacan de los Sprints 5 y 6 y se agrupan en un sprint final dedicado (para que el Dr. Javier Mendoza revise el avance sin IA antes), usando Gemini por API — pago todavía sin resolver. Detalle completo en el historial de git de este archivo si hace falta.

**Esta sesión (26 de agosto):** el usuario compartió dos documentos reales de auditoría para destrabar el Sprint 5 — un Excel de cálculo de materialidad y un `.xlsm` de evaluación de riesgos (plantilla genérica). El análisis de ambos (lectura directa de las fórmulas/celdas del `.xlsx`, no solo los valores) resolvió `HANDOFF.md` §14.2 sin esperar al tutor: el redondeo es criterio manual del auditor, y las bandas del mapa de calor no están definidas en ningún lado (se dejaron como decisión del frontend). En el camino se encontró un choque real entre la decisión de alcance del usuario (materialidad global + desempeño) y el esquema base (que solo modelaba el paso 1) — resuelto con una migración aditiva nueva, confirmada explícitamente con el usuario antes de escribirla.

Se planificó (`EnterPlanMode`/`ExitPlanMode`, plan aprobado) e implementó el Sprint 5 completo: `materialidad` (fase 4.1, cálculo de dos pasos) y `riesgo` (fase 4.3, matriz + mapa de calor), en el paquete `modules/riesgo/` tal cual lo sugiere `HANDOFF.md` §11. Fue el primer CRUD real del proyecto (`riesgo.fase_id` no es único, a diferencia de todo lo de Sprint 4) y la primera vez que se mapea una columna `GENERATED ALWAYS` de Postgres (`riesgo.puntuacion`) — ambos funcionaron al primer intento real, verificados con tests dedicados. También se encontró y corrigió en el camino una inconsistencia de escala en el Excel real (`rango_pie_min/max` en puntos porcentuales vs. `porcentaje_seleccionado` en fracción) antes de que llegara a producción, gracias a la verificación manual contra el ejemplo numérico exacto del Excel.

61/61 tests pasando (13 nuevos), verificados con `mvn clean test` desde cero. Verificación manual completa con `curl` contra la app real: el ejemplo numérico exacto del Excel de materialidad reprodujo los mismos resultados de punta a punta; CRUD de riesgos + mapa de calor (25 celdas, conteos correctos); subida de evidencia con `contexto=MATERIALIDAD` (confirma que la migración V2 funciona); 409 sobre fase `APROBADO` en ambos módulos.

La base de Docker Compose queda corriendo (`docker compose up -d`) para la siguiente sesión; la app quedó detenida. Pendiente: el usuario debe hacer el commit del Sprint 5 manualmente (mensaje sugerido: `feat: sprint 5 - materialidad, matriz de riesgos y mapa de calor`).

Pendiente inmediato: arrancar el Sprint 6 (Muestreo de auditoría, sin candidatos IA) — sigue bloqueado por la fórmula del intervalo de muestreo (`HANDOFF.md` §14.1), sin resolver todavía y sin un documento de referencia como el que destrabó la materialidad esta sesión.
