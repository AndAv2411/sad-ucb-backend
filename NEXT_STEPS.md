# NEXT_STEPS — Estado del desarrollo del backend SAD-UCB

> **Propósito de este archivo.** Claude Code no recuerda sesiones anteriores. Este archivo es la memoria del proyecto entre sesiones: qué está hecho, qué sigue, y qué decisiones se tomaron sobre la marcha.
>
> **Actualízalo al final de cada sesión de trabajo**, antes de cerrar VS Code. Cuesta dos minutos y evita perder media hora reconstruyendo contexto la próxima vez.

---

## Estado actual

**Última actualización:** 19 de agosto de 2026
**Sprint activo:** Sprint 0 — Setup de infraestructura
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

### En curso

Nada todavía. Siguiente paso: Sprint 1 — Seguridad (JWT, login/registro/logout/refresh, `token_revocado`, CRUD de usuarios, guard de SUPERADMIN).

---

## Próximo sprint: Sprint 1 — Seguridad

**Objetivo:** JWT (login/registro/logout/refresh), tabla `token_revocado`, CRUD de usuarios, guard de SUPERADMIN. Ver `HANDOFF.md` §10 (inventario de endpoints de autenticación y gestión de usuarios) y §11 (paquete `security/`).

### Definition of done (sugerido, confirmar al iniciar el sprint)

- [ ] `POST /auth/register`, `/auth/login`, `/auth/logout`, `/auth/refresh`, `GET /auth/me`
- [ ] `JwtService` + `JwtAuthenticationFilter` + `CustomUserDetails`
- [ ] Logout revoca el JWT insertando en `token_revocado`
- [ ] CRUD `/usuarios` (solo SUPERADMIN): listar paginado, crear, editar, borrado lógico (`activo = false`)
- [ ] Tests de integración sobre login/logout/refresh y sobre el guard de SUPERADMIN
- [ ] Commit hecho: `feat: sprint 1 - seguridad JWT y CRUD usuarios`

### Prompt para la siguiente sesión

```
Lee HANDOFF.md y NEXT_STEPS.md en la raíz del proyecto.

Implementa el Sprint 1 (Seguridad) según HANDOFF.md secciones 10 y 11.

Muéstrame el plan antes de escribir código.
```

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
- [ ] Commit hecho: `feat: sprint 0 - infraestructura local y migraciones` — **pendiente, a confirmar con el usuario**

---

## Sprints siguientes (resumen)

Ver `HANDOFF.md` sección 12 para el plan completo con duraciones.

| Sprint | Contenido | Estado |
|---|---|---|
| 0 | Infraestructura local, Flyway, Docker Compose | ✅ Completado |
| 1 | Seguridad: JWT, login/registro, CRUD usuarios, guard SUPERADMIN | Próximo |
| 2 | Proyectos, miembros, seeding de las 10 fases, `ProyectoSecurity`, dashboard | Pendiente |
| 3 | Motor de flujo: máquina de estados, historial, notificaciones, auditoría | Pendiente |
| 4 | Contenido fases 1 y 2 + `StorageService` (GCS) + evidencias | Pendiente |
| 5 | Materialidad, matriz de riesgos, mapa de calor, integración IA | Pendiente |
| 6 | Muestreo completo (Excel, candidatos IA, cálculo, resultado) | Pendiente |
| 7 | MPA (.docx), programas de auditoría, diccionario, hallazgos, evaluación | Pendiente |
| 8 | Hardening: tests, despliegue a Cloud Run, documentación | Pendiente |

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

---

## Deuda técnica y pendientes

Anota aquí lo que se dejó a medias para no olvidarlo.

- [ ] Validar todo el `pom.xml` contra Maven Central (las versiones de terceros fueron estimadas)
- [ ] Definir la escala de nota en `evaluacion` y agregar el CHECK constraint
- [ ] Confirmar con el Dr. Mendoza la fórmula del intervalo de muestreo (bloquea el Sprint 6)
- [ ] Confirmar la regla de redondeo de la materialidad (bloquea el Sprint 5)
- [ ] Definir cómo se calcula el "Progreso %" de cada fase padre

Ver `HANDOFF.md` sección 14 para la lista completa de puntos abiertos con los tutores.

---

## Notas de la última sesión

_(Reemplaza esta sección al final de cada jornada de trabajo)_

Sprint 0 completado end-to-end: `docker-compose.yml` levanta `pgvector/pgvector:pg18`, Flyway aplica `V1__baseline.sql` (copia verbatim del schema) tanto en Testcontainers (`mvn test`) como en la base local (`mvn spring-boot:run -Dspring-boot.run.profiles=dev`), y se verificaron las 28 tablas con `psql \dt`. `/actuator/health` responde `UP` con el perfil `dev`.

Dos gotchas de infraestructura documentados en la tabla de decisiones arriba: el layout de volumen de Postgres 18+ y `asCompatibleSubstituteFor` para la imagen pgvector en Testcontainers.

La base de Docker Compose queda corriendo (`docker compose up -d`) para la siguiente sesión. Falta el commit del Sprint 0 — no se hizo automáticamente, pendiente de confirmación.

Pendiente inmediato: arrancar el Sprint 1 (Seguridad — JWT, CRUD usuarios).
