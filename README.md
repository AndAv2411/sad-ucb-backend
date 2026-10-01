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

Si al arrancar no hay ningún ADMINISTRADOR **activo** en la base, se crea uno (o se reactiva la cuenta, si ya existía con ese correo). En el perfil `dev` los datos tienen valores por defecto; fuera de `dev` no tienen ninguno, así que el mecanismo solo actúa si se configuran a propósito —es el rescate para cuando nadie puede administrar el sistema— y, sin ellos ni un administrador activo, la app se niega a arrancar.

| Campo | Valor por defecto | Variable de entorno para cambiarlo |
|---|---|---|
| Email | `admin@ucb.edu.bo` | `BOOTSTRAP_ADMIN_EMAIL` |
| Contraseña | `admin123` | `BOOTSTRAP_ADMIN_PASSWORD` |
| Nombre | `Administrador SAD-UCB` | `BOOTSTRAP_ADMIN_NOMBRE` |

### Documentación interactiva de la API

Con la app corriendo:
- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI JSON crudo: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

**Solo existen en el perfil `dev`**; fuera de él responden 404. El porqué, en [Seguridad](#seguridad).

## Seguridad

Lo que el backend aplica por sí mismo —no el frontend—, con el motivo de cada decisión en
[`HANDOFF.md`](HANDOFF.md).

**Documentación de la API solo en desarrollo.** Swagger UI y `/v3/api-docs` están **apagados por
defecto** y se encienden únicamente en el perfil `dev`:

```yaml
# application.yaml — rige en cualquier entorno
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

```yaml
# application-dev.yaml — solo con el perfil dev, pisa lo anterior
springdoc:
  api-docs:
    enabled: true
  swagger-ui:
    enabled: true
```

Que la documentación sea pública no abre ningún endpoint —cada uno sigue exigiendo su token y su rol—,
pero en producción le entregaría a cualquiera el mapa completo de la API: cada ruta, cada parámetro, qué
es público y qué no. Si hace falta en un entorno real, se enciende a propósito con
`SPRINGDOC_API_DOCS_ENABLED=true` y `SPRINGDOC_SWAGGER_UI_ENABLED=true`. Lo fija
`ErroresDeSpringMvcTest.laDocumentacionDeLaApiNoSeExponeFueraDeDev`, que funciona porque los tests
corren sin el perfil `dev` y ven la misma configuración que un despliegue.

**Fuera de `dev`, todo arranca cerrado.** Es el mismo criterio de la línea anterior aplicado al resto:
sin el perfil `dev` no hay base de datos configurada (la app no arranca, en vez de conectarse a una por
defecto) ni credenciales de administrador conocidas. Y si no queda ningún administrador activo ni hay
configuración de rescate (`BOOTSTRAP_ADMIN_*`), la app se niega a arrancar: es preferible a un sistema
que funciona y nadie puede administrar.

**Sesiones.**
- JWT: access token de 30 minutos y refresh token de 7 días, **rotativo** — cada renovación invalida
  el refresh usado.
- **Cerrar sesión revoca el par completo** (access y refresh) de ese dispositivo, sin que el cliente
  tenga que mandar nada.
- **Cambiar la contraseña cierra todas las sesiones**, en cualquier dispositivo.
- Las revocaciones vencidas se purgan solas, una vez por día (`SAD_UCB_TOKENS_PURGA_CRON`).

**Contraseñas.** Política de 8 a 72 bytes con al menos una letra y un número (NIST SP 800-63B: largo
antes que reglas de composición), con hash bcrypt. Como no hay servicio de correo, un administrador
puede **restablecer** la contraseña de otra persona: el sistema genera una temporal, la muestra una
sola vez, y mientras no se defina una propia **toda la API responde 403** salvo el perfil, el cambio
de contraseña y el cierre de sesión.

**Permisos.** RBAC por proyecto: el rol de cada persona depende del proyecto, no del sistema. El
`ADMINISTRADOR` administra usuarios y ve todos los proyectos, pero **solo lee** los que no son suyos:
separación de funciones a propósito.

**Errores.** Siempre `ProblemDetail` (RFC 7807), nunca una traza de stack ni un mensaje interno de
Spring. Los errores de validación responden **400 nombrando el campo**, siempre en español, sin
importar el idioma del navegador.

**Bitácora.** Las acciones de administración de usuarios, las transiciones de fase y el borrado
de proyectos quedan registrados, sin la contraseña. Es de solo lectura desde la aplicación.

**Lo que no está resuelto, dicho a propósito:**
- **No hay límite de intentos** en los endpoints públicos de `/auth`. Va en la infraestructura
  (Cloud Run, balanceador) al desplegar, no en el código — anotado en `NEXT_STEPS.md`.
- **El registro confirma si un correo ya tiene cuenta.** Sin servicio de correo no hay forma de
  ocultarlo sin romperle el flujo a quien de verdad olvidó que estaba registrado. El login no lo
  revela. Decisión razonada en `HANDOFF.md`.
- **La bitácora la escribe la propia aplicación**, así que quien tenga acceso directo a la base
  podría alterarla. Un registro inalterable (NIST SP 800-53 AU-9) queda fuera de alcance.

## Variables de entorno

Todas tienen un default razonable para desarrollo local — solo hace falta setearlas en un despliegue real.

| Variable | Para qué | Default (dev) |
|---|---|---|
| `JWT_SECRET` | Firma de los tokens JWT | secreto de desarrollo, inseguro a propósito |
| `SAD_UCB_STORAGE_TIPO` | `local` (filesystem) o `gcs` (Google Cloud Storage, todavía sin probar contra un bucket real) | `local` |
| `SAD_UCB_STORAGE_DIR` | Carpeta donde se guardan los archivos subidos, si `SAD_UCB_STORAGE_TIPO=local` | `./data/evidencias` |
| `GCS_BUCKET` | Bucket de GCS, si `SAD_UCB_STORAGE_TIPO=gcs` | `sad-ucb-dev` |
| `SAD_UCB_CORS_ALLOWED_ORIGINS` | Orígenes permitidos por CORS, separados por coma | `http://localhost:5173,http://localhost:3000,http://localhost:4200` |
| `BOOTSTRAP_ADMIN_EMAIL` / `_PASSWORD` / `_NOMBRE` | Credenciales del ADMINISTRADOR inicial, o de rescate fuera de `dev` | en `dev`, ver tabla de arriba; fuera, vacías |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Conexión a la base, fuera del perfil `dev` (que ya trae `localhost:5432` hardcodeado) | — |
| `SAD_UCB_IA_URL` | URL del servicio de IA (Python). Vacía, los endpoints de IA responden 503 y el resto sigue igual | vacía |
| `SAD_UCB_IA_TIMEOUT_RESPUESTA` | Tope para esperar al servicio de IA | `5m` |
| `SAD_UCB_GOOGLE_CLIENT_ID` | Client ID de Google para «Continuar con Google» (público; el *client secret* no se usa). Vacío, los endpoints `/auth/google*` responden 503 | vacío (en el perfil `dev`, el del proyecto `sad-ucb`) |
| `SAD_UCB_GOOGLE_DOMINIOS_PERMITIDOS` | Dominios de correo admitidos al entrar con Google, separados por coma. Vacío = cualquier cuenta de Google | vacío |
| `SPRINGDOC_API_DOCS_ENABLED` / `SPRINGDOC_SWAGGER_UI_ENABLED` | Encender a propósito la documentación de la API fuera de `dev` | `false` (`true` en `dev`) |
| `SAD_UCB_TOKENS_PURGA_CRON` | Cuándo se purgan las revocaciones de tokens vencidas | `0 30 3 * * *` (3:30, todos los días) |

## Tests

```bash
./mvnw clean test
```

Corre la suite completa de tests de integración (Testcontainers levanta su propio Postgres por corrida — necesita Docker corriendo, no toca la base de `docker compose`). **411 tests.** Casi todos son de integración reales contra la app completa (`MockMvc` + Spring context), no mocks aislados; unos pocos son unitarios puros, donde no hace falta levantar nada (el generador de contraseñas temporales, el modelo de riesgo). Corren **sin** el perfil `dev`, así que ven la misma configuración que un despliegue.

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

Build multi-stage (`eclipse-temurin:21-jdk` para compilar, `eclipse-temurin:21-jre` para correr), usuario no-root, sin perfil `dev` — la configuración fuera de `dev` se arma enteramente con variables de entorno (binding relajado de Spring Boot), no hace falta un `application-prod.yaml`. Como corre sin `dev`, **la imagen no expone Swagger** (ver [Seguridad](#seguridad)).

## Estructura del proyecto

```
src/main/java/bo/edu/ucb/saducb/
├── common/          # ProblemDetail (RFC 7807), excepciones compartidas, auditoría
├── security/        # JWT, RBAC por proyecto (ProyectoSecurity), CustomUserDetails
├── shared/          # StorageService (abstrae local/GCS) e IaClient (cliente del servicio de IA)
├── config/          # Seguridad y CORS, OpenAPI, caché, idioma de la validación, tareas programadas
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
| [`sad_ucb_cambios.md`](sad_ucb_cambios.md) | Changelog del diseño original del esquema (de 24 a 28 tablas) |
| `sad_ucb_postgresql.sql` / `sad_ucb_vertabelo.sql` | Documentación de referencia del esquema completo (no son leídos por Docker ni Flyway — la fuente real es `V1__baseline.sql` + las migraciones) |

## Estado del proyecto

Backend funcionalmente completo para el flujo de planificación de auditoría (conocimiento de la entidad → alcance → control interno → riesgos y materialidad → MPA), con invitaciones, notificaciones, diccionario y hallazgos. Pendiente, bloqueado por factores externos a este repo:

- **Integración con IA** (sugerencias de riesgos, candidatos de muestreo) — diseñada, sin implementar, a la espera de resolver el método de pago de la API de Gemini. Lo único que ya existe es la carga de la base de conocimiento desde el diccionario (`POST/DELETE /diccionario/{id}/ia`), que responde 503 hasta que exista el servicio Python.
- **Despliegue real a Google Cloud** (Cloud Run + GCS) — el código de almacenamiento en GCS existe pero nunca se probó contra un bucket real, no hay cuenta de GCP todavía. Todo corre local por ahora.
- **Limitar intentos en los endpoints públicos de `/auth`** — va en la infraestructura, el día del despliegue.

## Autor

Andrés Mauricio Avilés Camacho — Ingeniería de Sistemas, UCB.
