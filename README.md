# SAD-UCB — Backend

[![CI](https://github.com/AndAv2411/sad-ucb-backend/actions/workflows/ci.yaml/badge.svg)](https://github.com/AndAv2411/sad-ucb-backend/actions/workflows/ci.yaml)

Backend del **Sistema de Auditoría Digital UCB (SAD-UCB)**: una API REST que digitaliza el proceso de planificación de una auditoría financiera (conocimiento de la entidad, alcance, control interno, riesgos, materialidad, muestreo, y la elaboración del Memorándum de Planificación de Auditoría), con flujo de aprobación entre roles operativos y revisores.

Trabajo dirigido de Ingeniería de Sistemas — Universidad Católica Boliviana (UCB).

## Stack

- **Java 21** / **Spring Boot 4.1.0** (Web, Security, Data JPA, Validation, Actuator)
- **PostgreSQL 18** (imagen `pgvector/pgvector:pg18` — el proyecto reserva la extensión pgvector para el futuro microservicio de IA) + **Flyway** para las migraciones
- **JWT** (access + refresh token con rotación) para autenticación, `springdoc-openapi` para la documentación de la API
- **Apache POI** para leer/generar Excel y Word (`.xlsx`, `.docx`)
- **Maven** (con Maven Wrapper — no hace falta tener Maven instalado)
- **Testcontainers** para los tests de integración (arrancan su propio Postgres efímero, no tocan la base de desarrollo)
- **Docker** / **GitHub Actions** para build e integración continua

Arquitectura: monolito modular, un paquete por sub-dominio bajo `modules/` (`seguridad`, `proyecto`, `fase`, `conocimiento`, `alcance`, `riesgo`, `muestreo`, `evidencia`, `ciclo`, `invitacion`, `diccionario`, `hallazgo`, `evaluacion`, `mpa`, `notificacion`, `dashboard`), más `common/` (excepciones, manejo global de errores) y `security/` (JWT, RBAC por proyecto).

## Prerrequisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) — para levantar Postgres local y para correr los tests (usan Testcontainers, necesitan Docker corriendo)
- JDK 21 (opcional tenerlo instalado aparte — el Maven Wrapper se encarga de Maven, pero igual hace falta un JDK 21 en el `PATH`)

No hace falta instalar Maven ni PostgreSQL a mano.

## Cómo levantar la app en local

```bash
# 1. Postgres local (Docker Compose)
docker compose up -d

# 2. La app, en el perfil "dev" (datasource local + siembra un usuario ADMINISTRADOR inicial)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**En PowerShell, el argumento `-D` va entre comillas:**

```powershell
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Sin comillas, PowerShell corta el argumento en el primer punto: Maven recibe `-Dspring-boot` y
`.run.profiles=dev` por separado, y falla con *"Unknown lifecycle phase `.run.profiles=dev`"*. En
Git Bash y en `cmd` funciona sin comillas. Otra forma, que evita el problema del todo, es pasar el
perfil por variable de entorno (dura lo que dure esa terminal):

```powershell
$env:SPRING_PROFILES_ACTIVE = "dev"
./mvnw spring-boot:run
```

(`set SPRING_PROFILES_ACTIVE=dev` es la sintaxis de `cmd`; en PowerShell no hace nada.)

**Sin el perfil `dev` la app no arranca**, a propósito: el `application.yaml` base no define ninguna
base de datos, así que falla con *"Failed to configure a DataSource: 'url' attribute is not
specified"*. Así un despliegue mal configurado se detiene en vez de conectarse a la base equivocada.

Confirmar que levantó:

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP"}
```

### Usuario de arranque

Solo en el perfil `dev`, si todavía no existe ningún ADMINISTRADOR en la base, se crea uno automáticamente al arrancar:

| Campo | Valor por defecto | Variable de entorno para cambiarlo |
|---|---|---|
| Email | `admin@ucb.edu.bo` | `BOOTSTRAP_ADMIN_EMAIL` |
| Contraseña | `admin123` | `BOOTSTRAP_ADMIN_PASSWORD` |
| Nombre | `Administrador SAD-UCB` | `BOOTSTRAP_ADMIN_NOMBRE` |

### Documentación interactiva de la API

Con la app corriendo:
- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI JSON crudo: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

**Solo existen en el perfil `dev`.** Fuera de él están apagados (`springdoc.*.enabled: false` en `application.yaml`) y responden 404: no abren ningún endpoint —cada uno sigue exigiendo su token y su rol—, pero en producción le entregarían a cualquiera el mapa completo de la API. Si hace falta en un entorno real, se encienden a propósito con `SPRINGDOC_API_DOCS_ENABLED=true` y `SPRINGDOC_SWAGGER_UI_ENABLED=true`.

## Variables de entorno

Todas tienen un default razonable para desarrollo local — solo hace falta setearlas en un despliegue real.

| Variable | Para qué | Default (dev) |
|---|---|---|
| `JWT_SECRET` | Firma de los tokens JWT | secreto de desarrollo, inseguro a propósito |
| `SAD_UCB_STORAGE_TIPO` | `local` (filesystem) o `gcs` (Google Cloud Storage, todavía sin probar contra un bucket real) | `local` |
| `SAD_UCB_STORAGE_DIR` | Carpeta donde se guardan los archivos subidos, si `SAD_UCB_STORAGE_TIPO=local` | `./data/evidencias` |
| `GCS_BUCKET` | Bucket de GCS, si `SAD_UCB_STORAGE_TIPO=gcs` | `sad-ucb-dev` |
| `SAD_UCB_CORS_ALLOWED_ORIGINS` | Orígenes permitidos por CORS, separados por coma | `http://localhost:5173,http://localhost:3000,http://localhost:4200` |
| `BOOTSTRAP_ADMIN_EMAIL` / `_PASSWORD` / `_NOMBRE` | Credenciales del ADMINISTRADOR inicial (solo perfil `dev`) | ver tabla de arriba |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Conexión a la base, fuera del perfil `dev` (que ya trae `localhost:5432` hardcodeado) | — |

## Tests

```bash
./mvnw clean test
```

Corre la suite completa de tests de integración (Testcontainers levanta su propio Postgres por corrida — necesita Docker corriendo, no toca la base de `docker compose`). Son tests reales contra la app completa (`MockMvc` + Spring context), no mocks aislados.

## Imagen Docker

```bash
docker build -t sad-ucb-backend .
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/sad_ucb \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=postgres \
  -e JWT_SECRET=cambiame \
  sad-ucb-backend
```

Build multi-stage (`eclipse-temurin:21-jdk` para compilar, `eclipse-temurin:21-jre` para correr), usuario no-root, sin perfil `dev` — la configuración fuera de `dev` se arma enteramente con variables de entorno (binding relajado de Spring Boot), no hace falta un `application-prod.yaml`.

## Estructura del proyecto

```
src/main/java/bo/edu/ucb/saducb/
├── common/          # ProblemDetail (RFC 7807), excepciones compartidas, auditoría
├── security/        # JWT, RBAC por proyecto (ProyectoSecurity), CustomUserDetails
├── shared/           # StorageService (abstrae local/GCS)
├── config/          # CORS, OpenAPI, etc.
└── modules/
    ├── seguridad/    # Usuarios, auth, tokens
    ├── proyecto/     # Proyectos, miembros
    ├── invitacion/   # Invitar miembros por email (aceptar/rechazar)
    ├── fase/         # Máquina de estados de las 11 sub-fases
    ├── conocimiento/ # 1.1 Entorno externo, 1.2 Naturaleza de la entidad
    ├── alcance/      # 2.1 Alcance y objetivos, 2.2 Tiempo y recursos
    ├── ciclo/        # Catálogo de ciclos de negocio (para emparejar evidencia)
    ├── evidencia/     # Subida/descarga de archivos, genérico por contexto
    ├── riesgo/        # 4.1 Materialidad, 4.3 Riesgos + mapa de calor
    ├── muestreo/      # 4.2 Muestreo de auditoría (MUM)
    ├── mpa/           # 5.2 Memorándum de Planificación de Auditoría
    ├── diccionario/   # Biblioteca de plantillas/normativa/videos
    ├── hallazgo/      # Hallazgos de auditoría
    ├── evaluacion/    # Nota del revisor sobre un miembro
    ├── notificacion/  # Notificaciones in-app
    └── dashboard/     # Resumen agregado del usuario
```

Convención por módulo: `entity/`, `repository/`, `dto/`, `service/`, `controller/`.

Las migraciones de base de datos están en `src/main/resources/db/migration/` (Flyway) — `V1__baseline.sql` es el esquema original y **nunca se edita**, todo cambio posterior es una migración aditiva nueva (`V2`, `V3`, ...).

## Documentación del proyecto

| Archivo | Para qué |
|---|---|
| [`HANDOFF.md`](HANDOFF.md) | Contexto completo de dominio: modelo de datos, reglas de negocio, máquina de estados, RBAC, decisiones cerradas |
| [`NEXT_STEPS.md`](NEXT_STEPS.md) | Qué está implementado, qué falta, decisiones tomadas sesión por sesión — la memoria del proyecto entre sesiones de trabajo |
| [`GUIA_ENDPOINTS_FRONTEND.md`](GUIA_ENDPOINTS_FRONTEND.md) | Cada pantalla del frontend mapeada a los endpoints exactos que necesita |
| [`PARA_FRONTEND_CLAUDE.md`](PARA_FRONTEND_CLAUDE.md) | Bootstrap de contexto para trabajar en el repo del frontend (Vue.js, aparte) |
| `sad_ucb_postgresql.sql` / `sad_ucb_vertabelo.sql` | Documentación de referencia del esquema completo (no son leídos por Docker ni Flyway — la fuente real es `V1__baseline.sql` + las migraciones) |

## Estado del proyecto

Backend funcionalmente completo para el flujo de planificación de auditoría (conocimiento de la entidad → alcance → control interno → riesgos y materialidad → MPA), con invitaciones, notificaciones, diccionario y hallazgos. Pendiente, bloqueado por factores externos a este repo:

- **Integración con IA** (sugerencias de riesgos, candidatos de muestreo, revisión del MPA) — diseñada, sin implementar, a la espera de resolver el método de pago de la API de Gemini.
- **Despliegue real a Google Cloud** (Cloud Run + GCS) — el código de almacenamiento en GCS existe pero nunca se probó contra un bucket real, no hay cuenta de GCP todavía. Todo corre local por ahora.

## Autor

Andrés Mauricio Avilés Camacho — Ingeniería de Sistemas, UCB.
