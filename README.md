# SAD-UCB — Backend

[![CI](https://github.com/AndAv2411/sad-ucb-backend/actions/workflows/ci.yaml/badge.svg)](https://github.com/AndAv2411/sad-ucb-backend/actions/workflows/ci.yaml)

Backend del **Sistema de Auditoría Digital UCB (SAD-UCB)**: una API REST que digitaliza la **planificación** de una
auditoría financiera en las 12 sub-fases que se enseñan en la Carrera de Contaduría Pública. Cubre el conocimiento
de la entidad, alcance y objetivos, tiempo y recursos, cuestionarios de control interno y flujogramas por ciclo,
materialidad, muestreo, riesgos y factores de fraude, asuntos clave, el Memorándum de Planificación y el programa de
auditoría. Tiene un flujo de tres firmas (preparado, revisado, aprobado) entre los roles de un equipo de auditoría y
un asistente de IA que sugiere con fuente normativa.

Trabajo dirigido de Ingeniería de Sistemas — Universidad Católica Boliviana (UCB). Repos hermanos:
`sad-ucb-frontend` (Vue 3) y `sad-ucb-ia` (servicio de IA en Python).

Cómo desplegar los tres repositorios (en local y en Google Cloud, también desde cero en otra cuenta) y operar el
servidor: `MANUAL-DESPLIEGUE.md`, en el repositorio `sad-ucb-frontend`.

## Stack

- **Java 21** / **Spring Boot 4.1.0** (Web, Security, Data JPA, Validation, Actuator)
- **PostgreSQL 18** con **pgvector** (imagen `pgvector/pgvector:pg18`; los vectores de la base de conocimientos los
  escribe y consulta el servicio de IA) + **Flyway** para las migraciones
- **JWT** (access + refresh token con rotación), inicio de sesión con **Google** (OpenID Connect) y
  `springdoc-openapi` para la documentación de la API
- **Apache POI** para leer y generar Excel y Word (`.xlsx`, `.docx`)
- **Maven** (con Maven Wrapper: no hace falta tener Maven instalado)
- **Testcontainers** para los tests de integración (levantan su propio Postgres efímero y no tocan la base de
  desarrollo) y **JaCoCo** para la cobertura
- **Docker** / **GitHub Actions** para build e integración continua

Arquitectura: monolito modular, un paquete por sub-dominio bajo `modules/`, más `common/` (excepciones, manejo
global de errores, bitácora), `security/` (JWT, RBAC por proyecto) y `shared/` (almacenamiento de archivos y cliente
del servicio de IA).

## Prerrequisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop/), para levantar Postgres local y para correr los
  tests (Testcontainers necesita Docker corriendo)
- JDK 21 en el `PATH` (el Maven Wrapper se encarga de Maven)

## Cómo levantar la app en local

```bash
# 1. Postgres local y draw.io (editor de flujogramas de la 3.2, en :8090)
docker compose up -d

# 2. La app, en el perfil "dev" (datasource local + siembra un usuario ADMINISTRADOR inicial)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**En PowerShell, el argumento `-D` va entre comillas:**

```powershell
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Sin comillas, PowerShell corta el argumento en el primer punto y Maven falla con *"Unknown lifecycle phase
`.run.profiles=dev`"*. Otra forma es pasar el perfil por variable de entorno: `$env:SPRING_PROFILES_ACTIVE = "dev"`.

Para las sugerencias de la IA, levantar el servicio de `sad-ucb-ia` y apuntarle con
`SAD_UCB_IA_URL=http://localhost:8000`. Sin esa variable, los endpoints de IA responden 503 y el resto del sistema
funciona igual.

**Sin el perfil `dev` la app no arranca**, a propósito: el `application.yaml` base no define ninguna base de datos,
así que falla con *"Failed to configure a DataSource"*. Así un despliegue mal configurado se detiene en vez de
conectarse a la base equivocada.

Confirmar que levantó:

```bash
curl http://localhost:8080/actuator/health
# {"status":"UP"}
```

### Usuario de arranque

Si al arrancar no hay ningún ADMINISTRADOR **activo** en la base, se crea uno (o se reactiva la cuenta, si ya existía
con ese correo). En el perfil `dev` los datos tienen valores por defecto. Fuera de `dev` no tienen ninguno: el
mecanismo solo actúa si se configura a propósito, como rescate cuando nadie puede administrar el sistema. Sin esa
configuración y sin un administrador activo, la app se niega a arrancar.

| Campo | Valor por defecto | Variable de entorno para cambiarlo |
|---|---|---|
| Email | `admin@ucb.edu.bo` | `BOOTSTRAP_ADMIN_EMAIL` |
| Contraseña | `admin123` | `BOOTSTRAP_ADMIN_PASSWORD` |
| Nombre | `Administrador SAD-UCB` | `BOOTSTRAP_ADMIN_NOMBRE` |

### Documentación interactiva de la API

Con la app corriendo en el perfil `dev`:
- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI JSON: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)

**Solo existen en el perfil `dev`**: fuera de él responden 404 (ver [Seguridad](#seguridad)).

## Seguridad

Lo que el backend aplica por sí mismo, no el frontend.

**Documentación de la API solo en desarrollo.** Swagger UI y `/v3/api-docs` están apagados en `application.yaml` y
se encienden en `application-dev.yaml`. Publicada, no abre ningún endpoint, pero le daría a cualquiera el mapa
completo de la API. Si hace falta en un entorno real, se enciende con `SPRINGDOC_API_DOCS_ENABLED=true` y
`SPRINGDOC_SWAGGER_UI_ENABLED=true`. Lo fija `ErroresDeSpringMvcTest.laDocumentacionDeLaApiNoSeExponeFueraDeDev`.

**Fuera de `dev`, todo arranca cerrado**: sin base de datos por defecto, sin credenciales de administrador conocidas
y sin registro con contraseña.

**Cuentas.**
- Las cuentas nuevas se crean **con Google** y un correo de un dominio admitido (`ucb.edu.bo` por defecto).
- El registro con correo y contraseña está **apagado** fuera de `dev` (`SAD_UCB_REGISTRO_CON_PASSWORD`): no puede
  comprobar que la persona sea dueña del correo. `POST /auth/register` responde 403 hasta que exista una
  verificación por correo.
- Vincular Google a una cuenta que tenía contraseña borra esa contraseña y cierra las sesiones abiertas.

**Sesiones.**
- JWT: access token de 30 minutos y refresh token de 7 días, **rotativo**: cada renovación invalida el refresh
  usado. Dos renovaciones simultáneas con el mismo refresh dan 401 a la segunda, nunca un 500.
- **Cerrar sesión revoca el par completo** (access y refresh) de ese dispositivo.
- **Cambiar la contraseña cierra todas las sesiones**, en cualquier dispositivo.
- Las revocaciones vencidas se purgan solas, una vez por día (`SAD_UCB_TOKENS_PURGA_CRON`).

**Contraseñas.** De 8 a 72 bytes con al menos una letra y un número (NIST SP 800-63B: largo antes que reglas de
composición), con hash bcrypt. Como no hay servicio de correo, un administrador puede **restablecer** la contraseña
de otra persona: el sistema genera una temporal y la muestra una sola vez. Mientras no se defina una propia, **toda
la API responde 403**, salvo el perfil, el cambio de contraseña y el cierre de sesión.

**Permisos.** RBAC por proyecto: el rol de cada persona depende del proyecto, no del sistema.
- Los roles de dirección (gerente, supervisor, socio) solo los otorga la dirección del proyecto. La excepción es un
  proyecto que todavía no tiene dirección.
- Quitar a otro miembro también es solo de la dirección. Cualquiera puede salir de un proyecto.
- El `ADMINISTRADOR` administra usuarios y ve todos los proyectos, pero **solo lee** los que no son suyos: separación
  de funciones a propósito.

**Contenido firmado.** Una sub-fase revisada o aprobada no se edita. Tampoco se borra ni se renombra un ciclo que
ella usa: responde 409 «Ciclo en uso».

**Errores.** Siempre `ProblemDetail` (RFC 7807), nunca una traza de stack. Los errores de validación responden **400
nombrando el campo**, siempre en español. Un error interno lleva un **código de referencia** (`X-Referencia`) que el
usuario ve y el administrador busca en «Estado del sistema».

**Bitácoras.** La del sistema registra la administración de usuarios (sin contraseñas), el banco de preguntas, las
firmas de las sub-fases, el borrado de archivos y de proyectos. La de cada proyecto registra la actividad del equipo
(ediciones, firmas, aceptaciones de la IA). Las dos son de solo lectura desde la aplicación.

**Lo que no está resuelto, dicho a propósito:**
- **No hay límite de intentos** en los endpoints públicos de `/auth`. Va en la infraestructura (Cloud Run,
  balanceador) al desplegar.
- **El servicio de IA no pide credenciales.** Hoy solo escucha en la máquina del backend. Antes de desplegarlo en la
  nube hace falta un token compartido o IAM.
- **La bitácora la escribe la propia aplicación**, así que quien tenga acceso directo a la base podría alterarla.
  Un registro inalterable (NIST SP 800-53 AU-9) queda fuera de alcance.

## Variables de entorno

Todas tienen un valor por defecto para desarrollo local, en `src/main/resources/application.yaml`. Solo hace falta
fijarlas en un despliegue.

| Variable | Para qué | Por defecto |
|---|---|---|
| `JWT_SECRET` | Firma de los tokens JWT | secreto de desarrollo, inseguro a propósito |
| `SPRING_DATASOURCE_URL` / `_USERNAME` / `_PASSWORD` | Conexión a la base, fuera del perfil `dev` | — |
| `BOOTSTRAP_ADMIN_EMAIL` / `_PASSWORD` / `_NOMBRE` | ADMINISTRADOR inicial, o de rescate fuera de `dev` | en `dev`, la tabla de arriba; fuera, vacías |
| `SAD_UCB_CORS_ALLOWED_ORIGINS` | Orígenes permitidos por CORS, separados por coma | `http://localhost:5173,http://localhost:3000,http://localhost:4200` |
| `SAD_UCB_STORAGE_TIPO` | `local` (disco) o `gcs` (Google Cloud Storage, sin probar contra un bucket real) | `local` |
| `SAD_UCB_STORAGE_DIR` | Carpeta de los archivos subidos, con `local` | `./data/evidencias` |
| `GCS_BUCKET` | Bucket de GCS, con `gcs` | `sad-ucb-dev` |
| `SAD_UCB_REGISTRO_CON_PASSWORD` | Permitir crear cuentas con correo y contraseña | `false` (`true` en `dev`) |
| `SAD_UCB_REGISTRO_DOMINIOS_PERMITIDOS` | Dominios con que se crea una cuenta, separados por coma | `ucb.edu.bo` |
| `SAD_UCB_GOOGLE_CLIENT_ID` | Client ID de Google (público; el *client secret* no se usa). Vacío, `/auth/google*` responde 503 | vacío (en `dev`, el del proyecto) |
| `SAD_UCB_GOOGLE_DOMINIOS_PERMITIDOS` | Dominios admitidos al crear una cuenta con Google. Vacío = cualquiera | vacío |
| `SAD_UCB_IA_URL` | URL del servicio de IA. Vacía, los endpoints de IA responden 503 | vacía |
| `SAD_UCB_IA_TOKEN` | Secreto compartido con el servicio de IA (el mismo `SAD_UCB_IA_TOKEN` allá), que lo exige en todo salvo `/health`. Vacío, solo en local; **obligatorio en Cloud Run** | vacío |
| `SAD_UCB_IA_TIMEOUT_RESPUESTA` | Tope para esperar al servicio de IA | `5m` |
| `SAD_UCB_IA_CONSULTAS_SIMULTANEAS` | Consultas a la IA que se atienden a la vez en todo el sistema | `1` |
| `SAD_UCB_IA_CONSULTAS_POR_PROYECTO` | Consultas que la IA responde por proyecto (una que falla no cuenta); `0`, sin límite | `10` |
| `SAD_UCB_SISTEMA_RETENCION_DIAS` | Días que se guardan los errores técnicos de «Estado del sistema» | `30` |
| `SAD_UCB_SISTEMA_ENLACE_REGISTROS` | Enlace a los registros completos (por ejemplo, Cloud Logging). Vacío, sin enlace | vacío |
| `SAD_UCB_TOKENS_PURGA_CRON` / `SAD_UCB_SISTEMA_PURGA_CRON` | Cuándo se purgan las revocaciones vencidas y los errores viejos | `0 30 3 * * *` / `0 45 3 * * *` |
| `SPRINGDOC_API_DOCS_ENABLED` / `SPRINGDOC_SWAGGER_UI_ENABLED` | Encender la documentación de la API fuera de `dev` | `false` (`true` en `dev`) |

## Tests

```bash
./mvnw clean test
```

Están separados por tipo (ver [`src/test/README.md`](src/test/README.md)):
- `src/test/unitarias/java`: sin Spring ni base, con Mockito.
- `src/test/integracion/java`: la app completa con `MockMvc` contra un Postgres propio de Testcontainers.

Corren **sin** el perfil `dev`, así que ven la misma configuración que un despliegue. La última corrida completa fue
de **828 tests**, el 2026-11-30 (con el piloto abajo, sin fallos), y tarda unos
10 minutos. La cobertura de JaCoCo queda en
`target/site/jacoco/index.html`. Para una sola clase: `./mvnw -q test -Dtest='Clase#metodo'`.

Testcontainers levanta sus Postgres en el mismo Docker que la base local. Con otra base en uso en ese Docker (por
ejemplo, un despliegue de prueba), conviene no correr la suite completa a la vez.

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

Build multi-stage (`eclipse-temurin:21-jdk` para compilar, `eclipse-temurin:21-jre` para correr), usuario no-root,
sin perfil `dev`. La configuración se arma entera con variables de entorno, así que no hace falta un
`application-prod.yaml`. La CI construye la imagen y comprueba que levante `UP`.

## Estructura del proyecto

```
src/main/java/bo/edu/ucb/saducb/
├── common/          # Excepciones, GlobalExceptionHandler (ProblemDetail), bitácora del sistema
├── security/        # JWT, RBAC por proyecto (ProyectoSecurity), filtro de contraseña temporal
├── shared/          # Almacenamiento de archivos (local o GCS) y cliente del servicio de IA
├── config/          # Seguridad y CORS, OpenAPI, caché, idioma de la validación, tareas programadas
└── modules/
    ├── seguridad/     # Usuarios, auth (contraseña y Google), tokens
    ├── proyecto/      # Proyectos, miembros y su declaración de independencia
    ├── invitacion/    # Invitar miembros (aceptar o rechazar)
    ├── fase/          # Las 12 sub-fases, su máquina de estados y los apartados de las fichas
    ├── conocimiento/  # 1.1 Entorno externo, 1.2 Naturaleza de la entidad
    ├── alcance/       # 2.1 Alcance y objetivos, 2.2 Tiempo y recursos
    ├── ciclo/         # Ciclos de negocio del proyecto (3.1 y 3.2)
    ├── cuestionario/  # 3.1 Preguntas de control interno y banco de preguntas
    ├── flujograma/    # 3.2 Flujogramas (draw.io) y entendimiento de cada ciclo
    ├── evidencia/     # Subida y descarga de archivos, con versiones
    ├── riesgo/        # 4.1 Materialidad, 4.3 Riesgos, mapa de calor y factores de fraude
    ├── muestreo/      # 4.2 Muestreo de auditoría
    ├── asunto/        # 5.1 Asuntos clave de auditoría
    ├── mpa/           # 5.2 Memorándum de Planificación de Auditoría
    ├── programa/      # 5.3 Programa de auditoría (procedimientos)
    ├── hallazgo/      # Hallazgos, con su impacto
    ├── evaluacion/    # Evaluación del equipo con rúbrica
    ├── nota/          # Notas por sub-fase, con fecha límite
    ├── actividad/     # Bitácora del proyecto
    ├── diccionario/   # Plantillas, normativa y videos; base de conocimientos de la IA
    ├── notificacion/  # Notificaciones en la aplicación
    ├── dashboard/     # Resumen del usuario
    └── sistema/       # Estado del sistema y errores técnicos
```

Convención por módulo: `entity/`, `repository/`, `dto/`, `service/`, `controller/`.

Las migraciones están en `src/main/resources/db/migration/` (Flyway). `V1__baseline.sql` es el esquema original.
Una migración aplicada **no se edita nunca**: todo cambio es una migración nueva. La más alta es la **V74**.
`sad_ucb_postgresql.sql` y `sad_ucb_vertabelo.sql` son documentación del esquema original; la fuente real son las
migraciones.

La documentación de trabajo (contexto del dominio, decisiones e historial) se mantiene fuera de este repositorio.

## Estado del proyecto

Todos los módulos de la planificación están implementados, incluida la IA. Las sugerencias de riesgos (4.3), asuntos
clave (5.1) y procedimientos (5.3) funcionan con Gemini y con un modelo local (Ollama), con el candado pedagógico:
nada se guarda solo y aceptar exige una justificación escrita.

El sistema se probó en una **prueba piloto** con estudiantes: frontend en Firebase Hosting, backend, base e IA en un
servidor propio. Pendiente:

- **Despliegue en Google Cloud** (Cloud Run, Cloud SQL y Cloud Storage): preparado y presupuestado, sin ejecutar.
- **Límite de intentos** en `/auth` y **autenticación** entre el backend y el servicio de IA, al desplegar.
- **Verificación por correo**, para volver a permitir cuentas con contraseña.

## Autor

Andrés Mauricio Avilés Camacho — Ingeniería de Sistemas, UCB.
