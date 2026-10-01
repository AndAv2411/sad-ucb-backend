# Guía de endpoints para el frontend — SAD-UCB

> **Para qué sirve este documento.** Mapea cada pantalla del [canvas de mockups](https://claude.ai/code/artifact/7b2bafde-03d7-4a13-a6b7-8e58d14eec11) (22 pantallas, corregidas y anotadas contra el backend real) a los endpoints exactos que necesita: cuándo se llaman, con qué datos, qué devuelven, qué rol hace falta, y qué errores hay que manejar. Es un complemento de `HANDOFF.md` (contexto de dominio completo) y `PARA_FRONTEND_CLAUDE.md` (bootstrap del repo) — este archivo va al detalle pantalla por pantalla.
>
> **Fuente de verdad real:** siempre `GET /v3/api-docs` (OpenAPI generado del código) o `/swagger-ui.html` con la app corriendo **en el perfil `dev`** (fuera de dev están apagados desde el 2026-09-22 y dan 404). Este documento se armó leyendo los DTOs, controllers y validaciones reales el 2026-09-03 — si algo no calza, el código manda.
>
> Las pantallas están numeradas como en el canvas (Figura 13 a Figura 34, más la adenda de invitaciones). La Figura 26 (Flujogramas) no tenía número en el documento de tesis original; la Figura 28 (Gestión de preguntas CI) quedó retirada — no tiene backend.

---

## 1. Convenciones generales

### Base URL y versión
Local: `http://localhost:8080`. Todo bajo `/api/v1/...` salvo los endpoints públicos de auth, que también van bajo `/api/v1/auth/...`.

### Autenticación
- Todos los endpoints salvo `POST /auth/register`, `POST /auth/login`, `POST /auth/refresh` requieren el header `Authorization: Bearer <accessToken>`.
- **Access token:** 30 minutos. **Refresh token:** 7 días, **con rotación** — cada `POST /auth/refresh` invalida el refresh token que se mandó y devuelve un par nuevo. Reusar un refresh token ya canjeado responde 401. Guardar siempre el par nuevo, descartar el viejo.
- `POST /auth/logout` revoca el access token actual **y el refresh token de su mismo par** (requiere el header). Los dos responden 401 después de esto. **[2026-09-21]** Hasta esa fecha revocaba solo el access, y el refresh seguía canjeable en `/auth/refresh` durante sus siete días de vida — o sea que cerrar sesión no cerraba la sesión. **No hay que mandar el refresh token**: el servidor sabe cuál es el de ese par, así que el cuerpo de la petición sigue vacío y el contrato no cambió. Cierra solo la sesión de ese dispositivo: las que la misma persona tenga abiertas en otros siguen funcionando (para cerrarlas todas está `POST /auth/cambiar-password`).
- No hay endpoint de "olvidé mi contraseña" **autogestionado** — el sistema no manda correos. Lo que hay desde el 2026-09-20 es que un ADMINISTRADOR restablezca la de otra persona (`POST /usuarios/{id}/resetear-password`, Figura 27).
- **⚠️ Contraseña temporal: afecta a TODA la API, no solo a una pantalla.** Cuando a alguien le restablecen la contraseña, su cuenta queda marcada y el backend le responde **403 a todo** salvo `GET /auth/me`, `POST /auth/cambiar-password` y `POST /auth/logout`, hasta que defina una propia. Ese 403 llega con `title: "Contraseña temporal"` (RFC 7807), a propósito **distinto** del 403 genérico de permisos (`title: "Acceso denegado"`): hay que distinguirlos, porque significan lo contrario. "No tienes permiso" es un callejón; este es un desvío con salida, y la sesión es **válida** — de hecho hace falta que lo sea para poder definir la contraseña nueva. Si el cliente trata cualquier 403 como sesión inválida y cierra la sesión, el candado termina **expulsando** al usuario en vez de mandarlo a donde tiene que ir. `GET /auth/me` trae `passwordTemporal: boolean`, que es la forma limpia de saberlo al arrancar sin esperar a comerse un 403.

### Formato de errores
Siempre [RFC 7807](https://www.rfc-editor.org/rfc/rfc7807) `ProblemDetail`, nunca un shape de error propio:
```json
{ "status": 409, "title": "Miembro duplicado", "detail": "El usuario 27 ya es miembro del proyecto 18", "instance": "/api/v1/proyectos/18/miembros" }
```
Mostrar `detail` al usuario suele ser suficiente — ya viene en español y explica el caso puntual. **[2026-09-21]** Eso vale también para los errores de validación (`title: "Error de validación"`), que los genera Bean Validation: hasta esa fecha su idioma lo elegía el header `Accept-Language` de quien llamaba, así que un navegador en inglés recibía "size must be between 0 and 200" en medio de una interfaz en español. Ahora está fijado en español del lado del servidor (`config/ValidacionConfig.java`), así que no hace falta traducir nada en el cliente.

También desde esa fecha, **pasarse del largo de una columna en las fases 1 y 2 devuelve 400 y no 500**: a esos DTO les faltaba `@Size`. El `detail` nombra el campo, con el formato `campo: mensaje` separado por `;` que el cliente ya parsea. Los campos de relato (`TEXT`) tienen además un tope de cordura de 5000 caracteres.

### Subida de archivos
Siempre `multipart/form-data`, nunca JSON con base64. Los campos que no son el archivo van como partes de texto del mismo multipart (no query string), salvo que se indique lo contrario.

### Descarga de archivos
Los endpoints de descarga (`/evidencias/{id}/download`, `/diccionario/{id}/download`) requieren el header `Authorization` — **no se pueden usar como `<a href="...">` directo**, el navegador no manda el header en un link simple. Hay que hacer `fetch`/`axios` con el header, recibir la respuesta como `Blob`, y disparar la descarga desde ahí (`URL.createObjectURL` + link invisible clickeado programáticamente). Con GCS activo (`sad-ucb.storage.tipo=gcs`, todavía no configurado en ningún ambiente real) el endpoint responde `302` con un `Location` a una signed URL en vez del archivo — el mismo código de `fetch` debe seguir la redirección (el comportamiento por defecto de `fetch`/`axios` ya lo hace).

### Paginación
Los endpoints paginados (`GET /usuarios`, `GET /proyectos`, `GET /notificaciones`, `GET /muestreo/poblacion`) usan `Pageable` de Spring — query params `?page=0&size=20&sort=campo,asc`. La respuesta trae `content` (el array) y un objeto `page` con `size`, `number`, `totalElements`, `totalPages`.

### CORS
Ya configurado — orígenes por defecto `http://localhost:5173` (Vite), `http://localhost:3000` (CRA), `http://localhost:4200` (Angular). Si el dev server corre en otro puerto, hay que agregarlo a la variable de entorno `SAD_UCB_CORS_ALLOWED_ORIGINS` del backend.

### Roles
- **Rol de sistema** (`Usuario.rolSistema`): `ADMINISTRADOR` | `USUARIO`. Gestiona usuarios, diccionario y bitácora. **[ACTUALIZACIÓN — 2026-09-20]** Se llamaba `SUPERADMIN` y tenía bypass total sobre cualquier proyecto; ahora su bypass es **de solo lectura**: entra a ver cualquier proyecto sin ser miembro, y recibe **403 en toda escritura** (preparar, aprobar, observar, editar formularios, subir o borrar evidencias, invitar, cambiar roles del equipo). Única excepción: `DELETE /proyectos/{id}`, que conserva. Si tiene que trabajar en un proyecto, hay que invitarlo como miembro. **Espejá esta regla en la UI**: si no, se dibujan botones que el servidor va a rechazar.
- **Rol de proyecto** (`ProyectoMiembro.rol`): `GERENTE`, `SUPERVISOR` (**revisores**) | `SENIOR`, `JUNIOR` (**operativos**). Un operativo prepara contenido/fases; un revisor aprueba u observa. Es por-proyecto: la misma persona puede ser GERENTE en un proyecto y JUNIOR en otro.
- Casi todos los endpoints de contenido de un proyecto piden **ser miembro** (cualquier rol) para leer/escribir — solo `preparar` (operativo), `aprobar`/`observar` (revisor), y borrar el proyecto (revisor) piden un rol específico. El detalle está en cada sección de abajo.

### El encabezado repetido: Preparado / Revisado / Aprobado
Aparece en **todas** las pantallas de contenido de fase (Figuras 21-25, 26, 29, 30, 31, y las 4 de muestreo). Es siempre el mismo mecanismo, documentado acá una sola vez:

| Acción en la UI | Endpoint | Rol | Body |
|---|---|---|---|
| Checkbox "Preparado" | `POST /fases/{id}/preparar` | operativo (SENIOR/JUNIOR) de ese proyecto | ninguno |
| Retirar de revisión (desde el 2026-09-22) | `POST /fases/{id}/retirar` | operativo (SENIOR/JUNIOR) | ninguno |
| Checkbox "Revisado" ✓ (aprobar) | `POST /fases/{id}/aprobar` | revisor (GERENTE/SUPERVISOR) | ninguno |
| Checkbox "Revisado" con comentario (rechazar) | `POST /fases/{id}/observar` | revisor | `{"comentario": "texto obligatorio"}` |
| Ver por qué se observó / historial de cambios | `GET /fases/{id}/historial` | miembro | — |
| Cargar el estado actual de la fase (para pintar los checkboxes) | `GET /fases/{id}` | miembro | — |

`GET /fases/{id}` devuelve `FaseResponse`: `id, proyectoId, fasePadre, codigo, nombre, orden, estado, preparadoPor, preparadoEn, revisadoPor, revisadoEn, comentarioObservacion`. `estado` es uno de `null | PREPARADO | APROBADO | OBSERVADO`.

**Mapeo estado → etiqueta de UI** (usar esta tabla en toda la app, es la que ya usan los mockups):

| `estado` | Etiqueta |
|---|---|
| `null` | "Por iniciar" |
| `PREPARADO` | "En revisión" |
| `APROBADO` | "Aprobado" |
| `OBSERVADO` | "Observado" |

**Reglas importantes:**
- No hay desbloqueo secuencial — cualquier operativo puede preparar cualquier sub-fase en cualquier momento, sin importar el estado de las anteriores (decisión deliberada, contradice a propósito el diseño original documentado en `HANDOFF.md` §6 regla 5).
- `APROBADO` es **terminal** — no existe endpoint para desaprobar. Si hace falta corregir algo después de aprobado, no hay vuelta atrás por API.
- Mientras una fase está `APROBADO`, **todos** sus endpoints de contenido (PUT del formulario, subir/borrar evidencia) responden 409 — hay que bloquear la edición en la UI cuando `estado === "APROBADO"`, no solo confiar en que el botón de guardar falle.
- ~~Una vez `PREPARADO`, no hay endpoint para "despreparar": si el operativo se equivoca, tiene que pedirle al revisor que observe.~~ **[ACTUALIZACIÓN 2026-09-22]** Ahora sí: `POST /fases/{id}/retirar` (operativo, solo desde `PREPARADO`) la devuelve a `OBSERVADO` si venía de una observación, o a `NULL` si no. 409 desde cualquier otro estado, incluido `APROBADO`. `FaseHistorialResponse` trae `retirada: boolean`: sin esa marca, retirar una sub-fase observada (`PREPARADO → OBSERVADO`) se leería igual que una observación del revisor. `estadoNuevo` puede venir `null` (volvió a "Por iniciar").

---

## 2. Autenticación y cuenta

### Figura 13 — Inicio de sesión
| Campo / acción | Endpoint | Notas |
|---|---|---|
| Formulario (correo, contraseña) → "Iniciar sesión" | `POST /auth/login` — body `{email, password}` | Devuelve `TokenResponse {accessToken, refreshToken, tokenType: "Bearer"}`. 401 si las credenciales son inválidas o el usuario está desactivado (`activo=false`) — mismo mensaje para ambos casos, no reveles cuál fue. |
| Botón "Registrarse" | navega a Figura 14 | — |

Guardar `accessToken`/`refreshToken` en el cliente (localStorage/memoria+cookie httpOnly según la estrategia del frontend — no está impuesto por el backend). Programar el refresh antes de que expire el access token (30 min) usando `POST /auth/refresh`.

### Figura 14 — Registro
| Campo / acción | Endpoint | Notas |
|---|---|---|
| Formulario (nombre, correo, contraseña, confirmar contraseña) → "Registrarse" | `POST /auth/register` — body `{nombre, email, password}` | **"Confirmar contraseña" es solo validación de frontend** — el backend no recibe ese campo, valídalo antes de mandar el request. `password`: **8 a 72 caracteres, con al menos una letra y al menos un número** (`@PasswordSegura`, ahora real en el backend, no solo en el navegador) — sin mayúsculas ni símbolos obligatorios. Si no cumple, 400 con `detail` en formato `"password: La contraseña debe tener entre 8 y 72 caracteres e incluir al menos una letra y un número."` (mismo formato `campo: mensaje` de siempre, asociable al campo). `email` debe ser un email válido y no estar ya registrado (409 `EmailYaRegistradoException` si ya existe). Devuelve `UsuarioResponse` (sin loguear automáticamente — después de registrar, hacé login vos mismo si querés dejarlo logueado directo). |
| Botón "Iniciar sesión" | navega a Figura 13 | — |

Todo registro público entra con `rolSistema = USUARIO`, fijo — no hay forma de auto-registrarse como ADMINISTRADOR.

---

## 3. Dashboard y proyecto

### Figura 15 — Dashboard
| Elemento | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /dashboard` | `DashboardResponse {proyectosRecientes: ProyectoListItemResponse[], contadoresPorEstado: {"POR_INICIAR": n, "EN_PROCESO": n, "EN_REVISION": n, "TERMINADO": n}, notificacionesNoLeidas: number}`. **Siempre autoscoped al usuario del token** — incluso ADMINISTRADOR ve solo lo suyo acá, no hay vista "global" de todo el sistema. Los contadores son sobre el **total** de proyectos del usuario, no solo los recientes que se listan. |
| Panel "Proyectos recientes" | mismo `proyectosRecientes` de arriba | `ProyectoListItemResponse {id, nombre, razonSocial, estado}` — click en un proyecto navega a Figura 17. |
| Link "Ver todos los proyectos" | navega a Figura 19 | — |
| Panel "Notificaciones" | `GET /notificaciones?page=0&size=N` (paginado) | `NotificacionResponse {id, mensaje, leido, proyectoId, faseId, creadoEn}`. Click en una notificación no leída → `PATCH /notificaciones/{id}/leer` (sin body) para marcarla. |
| Tarjeta de invitación (celeste, con Aceptar/Rechazar) | ver más abajo | **No sale de `GET /notificaciones` directo** — ver nota. |
| Botón "Nuevo Proyecto" | navega a Figura 16 | — |

**Nota importante sobre invitaciones en el dashboard:** el sistema de invitaciones (`módulo invitacion`, ver §3.2 de este documento) sí tiene backend real, pero `GET /notificaciones` sigue siendo **solo texto plano** (sin id de invitación asociado, sin botones de acción). Para pintar la tarjeta celeste con Aceptar/Rechazar hay que cruzar contra `GET /invitaciones` (propias, solo `PENDIENTE`) y usar el `id` de ahí para `POST /invitaciones/{id}/aceptar` o `.../rechazar`. La notificación de texto y la invitación accionable son dos fuentes separadas — combinalas en la UI (por ejemplo: pedí ambas al cargar el dashboard, y para cada notificación cuyo `mensaje` contenga "te invitó", buscá si hay una invitación pendiente al mismo `proyectoId`).

### Figura 20 — Dashboard del administrador
Mismo endpoint (`GET /dashboard`) y mismo contenido que la Figura 15 — la única diferencia es el nav. (En el canvas el mockup se llama `DashboardSuperadmin`, del nombre que el rol tenía hasta el 2026-09-20.)

| Nav item | Va a | Requiere |
|---|---|---|
| "Usuarios" | Figura 27 (Gestión de usuarios) | rol de sistema ADMINISTRADOR |
| "Bitácora" | Pantalla nueva (2026-09-20), sin figura en el canvas | rol de sistema ADMINISTRADOR |
| "Dashboard" | Figura 20 (esta misma pantalla) | — |

No existe ningún endpoint "global" de estadísticas del sistema completo — si más adelante hace falta un panel así, es trabajo nuevo, no está en el contrato actual.

### Figura 16 — Nuevo proyecto
| Campo / acción | Endpoint | Notas |
|---|---|---|
| Campo "Período" (ej. selector año + radio 1°/2° semestre, o texto libre validado) | — | **Obligatorio, formato `AAAA-N`** (`N` = `1` o `2`, ej. `"2026-1"`) — cualquier otro formato rechaza con 400. No lo calcules a partir de `fechaInicio`: es un dato explícito que el usuario elige, justamente porque el semestre académico no coincide con la mitad del calendario. |
| Datos generales → "Crear" | `POST /proyectos` — body `{nombre, razonSocial, fechaInicio, fechaFin, horasPresupuestadas, moneda, periodo, rolCreador, miembros: []}` | Manda **siempre** `miembros: []` — ver nota abajo sobre por qué. `fechaInicio`/`fechaFin` en formato `YYYY-MM-DD`. `moneda`: `"BOB"` \| `"USD"`. `horasPresupuestadas` ≥ 0. `periodo`: string `"AAAA-N"`, obligatorio (ver fila de arriba). `rolCreador`: el rol que el creador va a tener en **este** proyecto (`GERENTE`\|`SUPERVISOR`\|`SENIOR`\|`JUNIOR`) — es independiente de su rol en otros proyectos. Si `fechaFin < fechaInicio` → 400. Devuelve `ProyectoResponse {id, nombre, razonSocial, fechaInicio, fechaFin, horasPresupuestadas, moneda, estado, periodo, creadoPor, creadoEn}`. **[2026-09-24]** `creadoEn` es un **instante** (`TIMESTAMPTZ`, ISO 8601 con zona), no un `LocalDate` como `fechaInicio`/`fechaFin`: hay que convertirlo a la zona local antes de mostrarlo, o la fecha se corre un día; también siembra automáticamente las 11 sub-fases del proyecto, en la misma transacción. |
| Campo "Invitar al equipo" (email + rol) → botón "Invitar" | agrega a una lista **local** en memoria, no llama a la API todavía | — |
| Tabla "Invitaciones a enviar al crear el proyecto" | — | Solo estado local hasta que se confirma la creación. |
| Al confirmar "Crear" (ver arriba) | **después** de que `POST /proyectos` responda con el `id` real, un `POST /proyectos/{id}/invitaciones` por cada fila de la tabla | Body de cada uno: `{email, rol}`. Ver detalle completo del módulo de invitaciones en §3.2 más abajo. Si alguna invitación falla (email inexistente, ya es miembro), no deshagas la creación del proyecto — mostrale al usuario cuáles fallaron y por qué, dejá el proyecto creado. |

**Por qué "siempre `miembros: []`" y las invitaciones van aparte:** el request de creación técnicamente **sí** acepta una lista de `MiembroRequest {usuarioId, rol}` para agregar gente directo (sin invitación, sin consentimiento) en el mismo paso — es el mecanismo viejo, previo al módulo de invitaciones, y sigue existiendo por compatibilidad. Pero como el frontend no tiene forma de conocer el `usuarioId` de un colega (ver §3.2), no lo uses: dejá `miembros` vacío siempre y armá el equipo con invitaciones después de crear.

#### §3.2 — Módulo de invitaciones (usado desde varias pantallas)

Reemplaza el agregado directo como forma recomendada de sumar gente a un proyecto **ya existente**. Se armó porque `GET /usuarios` (la única forma de resolver un `usuarioId` a partir de un nombre/email) es exclusivo de ADMINISTRADOR — un miembro normal no tenía cómo buscar a un colega.

| Acción | Endpoint | Rol | Body / notas |
|---|---|---|---|
| Invitar a alguien por email | `POST /proyectos/{id}/invitaciones` | cualquier miembro del proyecto | `{email, rol}`. El backend resuelve el email a una cuenta existente **sin exponer el listado completo de usuarios**. Si no existe cuenta con ese email → 404 (no se manda invitación a alguien sin cuenta, el registro sigue cerrado). Si ya es miembro → 409. Si ya hay una invitación `PENDIENTE` para ese mismo usuario+proyecto → 409 (no se puede duplicar). Dispara una `Notificacion` normal al invitado. |
| Ver las invitaciones (todas, cualquier estado) de un proyecto | `GET /proyectos/{id}/invitaciones` | cualquier miembro | Útil para un panel de "invitaciones enviadas" en la página del proyecto, con su estado (`PENDIENTE`\|`ACEPTADA`\|`RECHAZADA`). |
| Ver mis invitaciones pendientes | `GET /invitaciones` | autoscoped al token, sin roles especiales | Solo trae las `PENDIENTE` propias — para el widget del dashboard. |
| Aceptar una invitación | `POST /invitaciones/{id}/aceptar` | solo el invitado (dueño de esa invitación) | Sin body. Crea el `ProyectoMiembro` con el `rol` que se propuso al invitar — **no** se puede cambiar el rol en este paso; si el rol propuesto está mal, hay que rechazar y volver a invitar. |
| Rechazar una invitación | `POST /invitaciones/{id}/rechazar` | solo el invitado | Sin body. No crea membresía. |

`InvitacionResponse`: `{id, proyectoId, proyectoNombre, invitadoPorNombre, usuarioInvitadoId, usuarioInvitadoNombre, usuarioInvitadoEmail, rolPropuesto, estado, creadoEn, respondidoEn}` — trae los nombres ya resueltos, no hace falta un round-trip extra a `/usuarios` para mostrar quién invitó a quién.

### Figura 17 — Página principal del proyecto
| Elemento | Endpoint | Notas |
|---|---|---|
| Título, datos del proyecto | `GET /proyectos/{id}` | `ProyectoResponse`, ver Figura 16 para el shape. |
| Índice de fases (las 11 sub-fases agrupadas en 5 padres, con progreso) | `GET /proyectos/{id}/fases` | `FaseIndiceResponse[] = [{fasePadre, nombreFasePadre, progresoPorcentaje, fases: FaseResumenResponse[]}]`, siempre 5 elementos en ese orden fijo. `FaseResumenResponse {id, codigo, nombre, fasePadre, orden, estado}`. Click en una sub-fase navega a su pantalla correspondiente (ver secciones 4-7). |
| "Progreso: X%" por fase padre | mismo `progresoPorcentaje` de arriba | Mide **contenido cargado**, no aprobación: `% de sub-fases con estado != null` (es decir que ya pasaron por `PREPARADO` al menos una vez, sin importar si después quedaron `OBSERVADO` o llegaron a `APROBADO`). Un padre puede estar 100% y "En revisión" al mismo tiempo — eso es correcto, no un bug. |
| Estado por fila (Aprobado / En revisión / Por iniciar / Observado) | mismo `estado` por sub-fase, mapeado con la tabla de la sección 1 | No hay un campo de estado agregado por fase padre — si necesitás mostrar un solo estado por grupo, es criterio del frontend cómo resumir las 2-3 sub-fases (por ejemplo: "la más avanzada", o "Observado" si alguna lo está). |
| Botón "Nuevo Hallazgo" | `POST /proyectos/{id}/hallazgos` | body `HallazgoRequest {condicion, criterio, causa, efecto, recomendacion}` (todos opcionales como texto libre — sin validación `@NotBlank` en el backend, decisión de dejarlo abierto). Cualquier miembro puede crear/editar/borrar hallazgos (`esMiembro`, no se restringe a revisor). `GET /proyectos/{id}/hallazgos` para listarlos, `PUT /hallazgos/{id}` para editar, `DELETE /hallazgos/{id}` para borrar — no hay pantalla propia en el mockup para listarlos/editarlos, pero el endpoint está listo si hace falta agregar una. |
| Botón "Salir del proyecto" | `DELETE /proyectos/{id}/miembros/{miPropioUsuarioId}` | Mismo endpoint que sacar a otro miembro (ver Figura 27/gestión de miembros más abajo), llamado con tu propio id. Dos guards: (1) 409 si sos el **último miembro** del proyecto (lo dejaría huérfano); (2) 409 si el proyecto ya tenía un revisor y un operativo, y tu salida dejaría **cero** de alguno de los dos roles (nadie podría preparar/aprobar fases). El mensaje de error (`detail` del `ProblemDetail`) explica cuál de los dos casos es. |

### Figura 19 — Lista de proyectos
| Elemento | Endpoint | Notas |
|---|---|---|
| Tabla (paginada) | `GET /proyectos?page=0&size=N` | Un usuario normal ve solo los proyectos donde es miembro; ADMINISTRADOR ve todos, sin excepción — ese scoping no cambia con los filtros de abajo, ni siquiera combinado con `q`/`periodo`. Filas: `ProyectoListItemResponse {id, nombre, razonSocial, estado, periodo}`, mismo shape que en el dashboard. |
| Buscador (texto libre) | `GET /proyectos?q=texto` | Matchea parcial, sin distinguir mayúsculas, contra `nombre` **o** `razonSocial` — mismo parámetro y semántica que `q` en `GET /usuarios` (Figura 27), a propósito, para no tener dos convenciones de búsqueda distintas. Opcional — ausente o vacío trae el listado completo. **No resuelve acentos** (mismo criterio que en usuarios). Combina con `estado` y `periodo` (AND). |
| Filtro por estado | `GET /proyectos?estado=EN_PROCESO` (`POR_INICIAR`\|`EN_PROCESO`\|`EN_REVISION`\|`TERMINADO`) | Opcional, ausente trae todos los estados. |
| Desplegable "Período" | `GET /proyectos/periodos` para poblar las opciones (array de strings, ej. `["2026-2","2026-1"]`, descendente, sin nulos) → `GET /proyectos?periodo=2026-1` para filtrar | Cada semestre entra una cohorte nueva; este filtro es "mostrar lo de este semestre" sin tener que descargar todo el acumulado. Comparación **exacta**, no parcial (a diferencia de `q`) — `periodo=2026` no matchea `"2026-1"`. `GET /proyectos/periodos` tiene el mismo autoscoping que la tabla: un usuario normal solo ve los períodos de sus propios proyectos. Agregá a mano una opción fija "Sin período asignado" al desplegable (no viene de `/periodos`, que solo lista valores reales) — mandala como `?periodo=SIN_PERIODO`, un valor reservado que trae los proyectos con `periodo IS NULL` (los creados antes de que existiera el campo). Útil para que ADMINISTRADOR los encuentre y les asigne una cohorte cuando exista la edición de proyecto. |
| Botón "Nuevo proyecto" | navega a Figura 16 | — |

### Figura 18 — Diccionario
| Elemento | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /diccionario` (opcional `?categoria=DOCUMENTO` o `?categoria=VIDEO` para filtrar) | Abierto a **cualquier** usuario autenticado — no hace falta ser miembro de ningún proyecto, el diccionario no pertenece a un proyecto específico. `DiccionarioDocumentoResponse {id, categoria, nombre, descripcion, url, subidoPor, subidoEn}` — `categoria` es `"DOCUMENTO"` \| `"VIDEO"`. Para `VIDEO`, `url` es el link externo tal cual se guardó (YouTube/Drive/Vimeo); para `DOCUMENTO`, `url` es el endpoint de descarga (`/diccionario/{id}/download`), no un link directo. |
| Click en un documento | `GET /diccionario/{id}/download` (blob + header Authorization, igual que evidencias) | Solo válido para `categoria=DOCUMENTO` — sobre un `VIDEO` este endpoint responde 400 (usar la `url` del listado, que ya es el link externo). |
| Reproductor de video | `<video src={url}>` o embed según la plataforma, usando directo el `url` del listado | Sin autenticación de por medio, es un link externo público. |
| Botón "+" para agregar (solo visible a ADMINISTRADOR) | `POST /diccionario` (multipart) | Campos: `categoria` (`DOCUMENTO`\|`VIDEO`), `nombre`, `descripcion` (opcional; **es la sección** que agrupa el listado, máx. 80), `detalle` (opcional, **2026-09-28**: la descripción de texto libre, máx. 5.000; el frontend la manda en el **cuerpo** multipart y no en la URL, porque el backend rechaza con 400 una URL de más de ~8 KB y 5.000 caracteres con muchas tildes llegan a 30 KB), y **o bien** `archivo` (si `categoria=DOCUMENTO`) **o bien** `url` (si `categoria=VIDEO`) — nunca ambos. Solo ADMINISTRADOR (`hasRole('ADMINISTRADOR')`), 403 para cualquier otro. **Whitelist de MIME distinta a la de evidencias** — para diccionario solo `application/pdf`, `application/msword`, `.docx`, `application/vnd.ms-excel`, `.xlsx` — **no acepta imágenes** (`image/png`/`image/jpeg` sí están permitidas en evidencias, pero no acá). |
| Lápiz de cada entrada (solo ADMINISTRADOR) · **2026-09-28** | `PUT /diccionario/{id}` (JSON) | `{nombre, descripcion, detalle, url}`: reemplazo completo, lo que llega en `null` queda vacío. `url` solo en un `VIDEO` (obligatoria, http/https); en un `DOCUMENTO` tiene que ir `null` o responde 400 diciendo cómo cambiar el archivo. **No** cambia la categoría ni el archivo —para subir otra versión se elimina y se agrega—, y por eso tampoco el estado en la base de la IA: un documento indexado sigue indexado con los mismos fragmentos. Largos: 400 `Error de validación` nombrando el campo. |
| Botón "Eliminar" (solo ADMINISTRADOR) | `DELETE /diccionario/{id}` | Solo ADMINISTRADOR. |

---

## 4. Fase 1-2: Conocimiento y alcance

Todas estas pantallas comparten el encabezado Preparado/Revisado de la sección 1 — no se repite acá.

### Figura 21 — Entorno externo (1.1)
| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/entorno-externo` | `EntornoExternoResponse {sectorEconomico, marcoRegulatorio, marcoNormativo, factoresEconomicosActuales, objetivosEstrategias, competidores: CompetidorDto[]}`. 200 con campos en `null`/lista vacía si todavía no se llenó — nunca 404. |
| Sector económico, Marco regulatorio, Marco normativo, Factores económicos actuales, Objetivos/estrategias/riesgos del negocio, tabla de Competidores → "Guardar" | `PUT /fases/{id}/entorno-externo` | Body `EntornoExternoRequest` mismo shape que la respuesta. Los 5 campos de texto son opcionales (sin `@NotBlank`). **[ACTUALIZACIÓN — 2026-09-19]** `marcoRegulatorioEspecifico` se partió en dos: `marcoRegulatorio` (leyes, entes reguladores y obligaciones del sector que rigen a la entidad) y `marcoNormativo` (normas contables con las que se preparan los estados financieros y normas de auditoría del encargo). Se sumó `objetivosEstrategias`. Migración `V20`: la columna vieja se renombró, así que el dato ya cargado se conserva bajo `marcoRegulatorio`. **La tabla de competidores es reemplazo completo** — mandá siempre la lista entera (no hay endpoints CRUD por competidor individual), el backend borra e inserta de nuevo dentro de la misma transacción. `CompetidorDto {razonSocial, orden}` — `razonSocial` es obligatorio (`@NotBlank`) si el competidor está en la lista. |

### Figura 22 — Naturaleza de la entidad (1.2)
| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/naturaleza-entidad` | `NaturalezaEntidadResponse {actividadPrincipal, estructuraPropiedad, principalesClientes}` — 200 con `null` si no se llenó. |
| Actividad principal, Estructura de Propiedad/Gobernanza, Principales clientes → "Guardar" | `PUT /fases/{id}/naturaleza-entidad` | Los 3 campos son `String` libre, opcionales. **"Estructura de Propiedad/Gobernanza" se ve como dropdown en el mockup pero en el backend es texto libre sin enum** — el frontend decide qué opciones sugerir (S.A., S.R.L., unipersonal...), no hay validación de valores permitidos. |

### Figura 23 — Alcance y objetivos (2.1)
| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/alcance-objetivo` | `AlcanceObjetivoResponse {objetivoPrincipal, objetivosEspecificos, alcanceTrabajo, equipo: MiembroEquipoDto[]}`. |
| Objetivo Principal, Objetivos específicos, Alcance del trabajo, tabla "Equipo del encargo" → "Guardar" | `PUT /fases/{id}/alcance-objetivo` | `objetivosEspecificos` es **un objetivo por línea** (desde el 2026-09-22): sigue siendo un solo `String`, pero el frontend lo edita como lista y lo une con `\n`, y el borrador del MPA lo imprime numerado, uno por renglón. Al leerlo se quita la numeración escrita a mano ("1. ", "- "), solo si la sigue un espacio (`ObjetivosEspecificos.partir` / `lib/objetivos.ts`). `alcanceTrabajo` es **un solo campo de texto**, no una lista de "alcances" (el mockup original mostraba una tabla ahí, no corresponde al backend real). "Equipo del encargo" **sí es una lista real** — reemplazo completo igual que competidores. `MiembroEquipoDto {nombre (@NotBlank), cargo, responsabilidad, orden}` — texto libre, **no está vinculado a `usuarioId`** de ningún `ProyectoMiembro` real, es solo texto para el documento. Este mismo equipo se reutiliza tal cual en la sección 3 del borrador del MPA (Figura 31). |

### Figura 24 — Tiempo y recursos (2.2)
| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/tiempo-recurso` | `TiempoRecursoResponse {presupuesto, moneda, fechaInicio, fechaFin, fechaTrabajoCampoInicio, fechaTrabajoCampoFin, fechaReunionCierreGerencia, sucursales: SucursalDto[], entregables: TipoEntregable[]}`. |
| Presupuesto + Moneda, 4 fechas, tabla "Sucursales a visitar", checkboxes "Entregables finales" → "Guardar" | `PUT /fases/{id}/tiempo-recurso` | `sucursales` es lista libre de texto (`SucursalDto {nombreSucursal (@NotBlank), orden}`), reemplazo completo. **`entregables` NO es texto libre — es un enum fijo de 3 valores**: `DICTAMEN`, `CARTA_CONTROL_INTERNO`, `INFORME_FISCAL`. En la UI van como checkboxes fijos (el mockup original los mostraba como filas editables, no corresponde). Mandá la lista de los que estén marcados, ej. `["DICTAMEN", "CARTA_CONTROL_INTERNO"]`. **[2026-09-22]** Los dos **rangos** de fecha ya no pueden ir para atrás: `fechaFin` anterior a `fechaInicio`, o `fechaTrabajoCampoFin` anterior a `fechaTrabajoCampoInicio`, dan **400 "Fechas inválidas"**. Una fecha sola (inicio sin fin, o al revés) es válida: la pantalla se llena de a poco. **No se valida nada más** — que el trabajo de campo caiga fuera del encargo, o que la reunión de cierre sea antes, se guarda sin chistar, porque es criterio del equipo. En la pantalla, los calendarios ya se limitan entre sí y el día inválido no se puede ni elegir. |

---

## 5. Fase 3: Control interno

Mismo layout para las dos — comparten catálogo de ciclos y el mismo mecanismo de subida de archivos (`evidencia`), solo cambia el `contexto`.

### El catálogo de ciclos (compartido entre 3.1 y 3.2, y usado en más lugares)
| Acción | Endpoint | Rol | Notas |
|---|---|---|---|
| Listar ciclos del proyecto | `GET /proyectos/{id}/ciclos` | miembro | `CicloAuditoriaResponse {id, proyectoId, nombre, descripcion, creadoEn}[]`. |
| Crear un ciclo nuevo | `POST /proyectos/{id}/ciclos` | miembro | Body `{nombre (@NotBlank), descripcion}`. 409 si ya existe un ciclo con ese `nombre` en el proyecto (`UNIQUE (proyecto_id, nombre)`). |
| Editar un ciclo | `PUT /ciclos/{id}` | miembro del proyecto dueño del ciclo | Mismo body que crear. |
| Borrar un ciclo | `DELETE /ciclos/{id}` | miembro del proyecto dueño del ciclo | **No borra la evidencia asociada** — solo la desetiqueta (`evidencia.ciclo_id` queda `null` por el `ON DELETE SET NULL`). |

**Es un catálogo único por proyecto, no uno por pantalla** — un ciclo creado desde Cuestionarios tiene que aparecer igual en Flujogramas. Poné el botón "+ Nuevo ciclo" en las dos pantallas.

**[ACTUALIZACIÓN — 2026-09-17] Las dos pantallas se organizan por ciclo, no por archivo.** El selector de ciclo se eliminó: hacía de filtro y de etiqueta a la vez y confundía (reporte del usuario). Ahora cada ciclo del catálogo es un bloque con sus archivos, su botón de subir y el estado del emparejamiento; renombrar y eliminar ciclos se hace desde ahí. Los archivos sin ciclo (datos viejos) se muestran aparte: **no hay endpoint para reasignarles uno**, así que la UI dice que hay que volver a subirlos dentro de un ciclo.

### Figura 25 — Cuestionarios de control interno (3.1)
| Elemento | Endpoint | Notas |
|---|---|---|
| Lista de ciclos, cada uno con sus archivos | `GET /proyectos/{id}/ciclos` (ver arriba) | La pantalla se arma por ciclo. Ya no hay selector: el `cicloId` de la subida sale del bloque desde el que se pulsó el botón. |
| Zona de subida → "Subir cuestionario" | `POST /evidencias` (multipart) | Campos: `archivo`, `faseId` (el id de la sub-fase 3.1), `contexto="CUESTIONARIO_CI"`, `cicloId` (opcional, el id del ciclo seleccionado), `descripcion` (opcional desde el 2026-09-22, hasta 500 caracteres; en blanco se guarda `null`, pasarse da 400 `"descripcion: ..."`). Whitelist de MIME (la de evidencias, no la de diccionario): PDF, PNG, JPEG, DOC, DOCX, XLS, XLSX — **máx. 25 MB**. `EvidenciaResponse {id, proyectoId, faseId, cicloId, contexto, nombreArchivo, descripcion, tipoMime, tamanoBytes, subidoPor, subidoEn}`. |
| Listado de cuestionarios subidos | `GET /proyectos/{id}/evidencias?contexto=CUESTIONARIO_CI` (agregá `&cicloId=N` si además filtrás por ciclo, y/o `&faseId=N` para traer solo las de una sub-fase puntual — los tres filtros son independientes y opcionales) | Array de `EvidenciaResponse`. `subidoPor` es solo el **id numérico** del usuario — para mostrar el nombre, cruzalo contra `GET /proyectos/{id}/miembros`. `faseId` es útil sobre todo para el bloque "Documentos de respaldo" (`contexto=OTRO`, presente en las 11 sub-fases): sin `faseId` el listado por proyecto trae mezclados los `OTRO` de todas las sub-fases; con `?faseId={id}&contexto=OTRO` trae solo los de esta pantalla, sin recortar en el cliente. |
| Botón "Descargar" por fila | `GET /evidencias/{id}/download` (blob + header Authorization) | Cualquier miembro del proyecto puede descargar cualquier evidencia, sin importar quién la subió. |
| Botón "Eliminar" por fila | `DELETE /evidencias/{id}` | **[2026-09-22]** Solo quien la subió puede borrarla — 403 para cualquier otro miembro del proyecto, incluido un revisor (`subidoPor` del listado es el id a comparar contra el usuario logueado; ocultá el botón si no coincide, no dejes que el 403 sea la primera noticia). Es **borrado lógico**: la evidencia deja de listarse y de poder descargarse (404), pero el archivo no se borra del storage. 409 si la fase ya está `APROBADO`. |
| Estado de cada ciclo ("Completo" / "Falta el flujograma") | Cruce manual: por cada ciclo, ¿hay alguna evidencia con `contexto=FLUJOGRAMA` y ese mismo `cicloId`? | Se pide `GET /proyectos/{id}/evidencias?contexto=FLUJOGRAMA` **una sola vez, sin `faseId`** (ese contexto solo existe en 3.2) y se agrupa por `cicloId` en el cliente. Implementado en `lib/ciclos.ts` del frontend. |

### Figura 26 — Flujogramas (3.2)
Idéntico a la Figura 25, dos únicos cambios:
- `contexto="FLUJOGRAMA"` en vez de `"CUESTIONARIO_CI"` al subir y al listar.
- El emparejamiento se invierte: cruza contra `contexto=CUESTIONARIO_CI` para mostrar "Completo" / "Falta el cuestionario".

### Figura 28 (retirada) — Gestión de preguntas CI
**No implementar.** No existe ninguna tabla `Cuestionario`/`Pregunta` en el backend — 3.1 es subida de archivos genérica, igual que 3.2, nunca se construyó el diseño estructurado Sí/No/N-A del mockup original. Si esta pantalla sigue en algún documento de referencia, es un diseño descartado.

---

## 6. Fase 4: Riesgos, materialidad y muestreo

### Figura 29 — Cálculo de materialidad (4.1)
| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/materialidad` | `MaterialidadResponse {empresaPie, puntoReferencia, valorBase, rangoPieMin, rangoPieMax, porcentajeSeleccionado, materialidadCriterioMin, materialidadCriterioMax, valorCalculado, valorRedondeado, rangoDesempenoMin, rangoDesempenoMax, porcentajeDesempeno, valorDesempenoCalculado, valorDesempenoRedondeado}`. 200 con todo en `null`/`false` si no se llenó (`MaterialidadResponse.vacio()`). |
| Checkbox "Empresa PIE o listada en bolsa", Punto de referencia, Valor base, Rango PIE % (min-max), % seleccionado, tabla "Materialidad global" (celda Redondeo), tabla "Materialidad de desempeño" (% desempeño, celda Redondeo) → "Guardar" | `PUT /fases/{id}/materialidad` | Body `MaterialidadRequest {empresaPie, puntoReferencia (máx 60 char, texto libre — el dropdown "Utilidad antes de impuestos" es solo sugerencia del frontend, no un enum), valorBase, rangoPieMin, rangoPieMax, porcentajeSeleccionado, valorRedondeado, porcentajeDesempeno, valorDesempenoRedondeado}`. **Importante:** `materialidadCriterioMin/Max`, `valorCalculado` y `valorDesempenoCalculado` son **de solo lectura, calculados por el servidor** — no van en el request, no se pueden editar a mano, se recalculan solos a partir de `valorBase`+`rangoPieMin/Max`+`porcentajeSeleccionado`/`porcentajeDesempeno`. Los campos "Redondeo" (`valorRedondeado`, `valorDesempenoRedondeado`) sí los escribe el usuario — es el criterio del auditor, no una fórmula. **[2026-09-23]** La materialidad de desempeño también tiene un **rango** (`rangoDesempenoMin`/`Max`, en puntos porcentuales, opcional): se elige primero y `porcentajeDesempeno` tiene que caer dentro (400 `"porcentajeDesempeno: ..."` si no). Lo mismo vale para `porcentajeSeleccionado` y el rango PIE (desde el 2026-09-22). Los bordes cuentan como dentro, y sin rango no se compara: que se elija antes lo exige la pantalla, no el API. Además, los siete campos numéricos rechazan negativos y pasarse de la columna (400). **[2026-09-23]** `valorDesempenoCalculado` sale de `valorRedondeado` y, **si viene en `null`, de `valorCalculado`** (hay prácticas de la cátedra que no redondean: 1.965.925,82 × 75 % = 1.474.444,37). El rango por base lo sugiere el frontend desde una tabla confirmada por dos casos (ingresos y total activo 0,5–1 % PIE / 0,5–3 % no PIE; utilidad antes de impuestos 3–5 % / 3–10 %; patrimonio 0,5–2 % / 1–5 %), y `empresaPie` decide la columna; el API no impone ninguna de las dos cosas. |
| Link "Subir estados financieros" | `POST /evidencias` con `contexto="ESTADOS_FINANCIEROS"`, `faseId` de 4.1 | Evidencia aparte, no es parte del formulario de materialidad — mismo mecanismo genérico que las demás subidas de archivo (ver Figura 25). |

### Figura 30 — Evaluación de riesgos (4.3)
| Elemento | Endpoint | Notas |
|---|---|---|
| Botón "Sugerencias de riesgos IA" | — | **Atenuado/deshabilitado con nota "Próximamente"** — diseñado (`HANDOFF.md` §7) pero bloqueado hasta el sprint de IA. No hay ningún endpoint detrás todavía. |
| Tabla "Matriz de riesgos", al cargar | `GET /fases/{id}/riesgos` | `RiesgoResponse[] {id, faseId, descripcion, categoria, manejoRiesgo, impacto, probabilidad, puntuacion, riesgoInherente, riesgoControl, riesgoIncorreccionMaterial, riesgoDeteccion, estrategiaControl, comentarios, sugeridoPorIa, referenciaNia, creadoEn, version}`. **[ACTUALIZACIÓN — 2026-09-17]** `puntuacion`, `riesgoInherente` y `riesgoIncorreccionMaterial` los calcula el servidor. |
| Fila nueva → "Guardar" | `POST /fases/{id}/riesgos` | Body `RiesgoRequest {descripcion (@NotBlank), categoria (máx 60), manejoRiesgo, impacto, probabilidad, estrategiaControl, comentarios, referenciaNia (máx 50), riesgoControl, riesgoDeteccion}`. **Modelo de riesgo de auditoría (2026-09-17):** `riesgoControl` y `riesgoDeteccion` son `ALTO`\|`MODERADO`\|`BAJO`, opcionales. El **riesgo inherente** es la banda de `puntuacion` (1–5 bajo · 6–12 moderado · 15–25 alto) y el de **incorrección material** sale de inherente × control (tabla en `ModeloRiesgoAuditoria`): los dos son de solo lectura y no van en el request. El de detección lo sugiere el sistema como inverso del de incorrección material, pero se guarda lo que mande el cliente. `manejoRiesgo`: `"MITIGAR"`\|`"ACEPTAR"`\|`"TRANSFERIR"`\|`"EVITAR"`. `impacto`/`probabilidad`: enteros **1 a 5** (`@Min(1) @Max(5)`). **`puntuacion` se calcula sola en el servidor (`impacto × probabilidad`) — no se manda en el request.** |
| Editar una fila | `PUT /riesgos/{id}` | Mismo body que crear. |
| Borrar una fila | `DELETE /riesgos/{id}` | — |
| Mapa de calor (grilla 5×5 debajo de la tabla) | `GET /fases/{id}/riesgos/mapa-calor` | `CeldaMapaCalor[] {impacto, probabilidad, puntuacion, cantidadRiesgos}` — una celda por cada combinación impacto×probabilidad que tenga al menos un riesgo (no vienen las 25 combinaciones si algunas están en cero, chequealo). **[ACTUALIZACIÓN — 2026-09-17]** El mapa sigue igual, pero su banda ya no es solo color: **es el riesgo inherente** del modelo de riesgo de auditoría, y por eso el backend ahora también la calcula (para el documento del MPA), con los mismos cortes que el frontend. El Excel de referencia (`0105_Risk-Assessment-Spreadsheet.xlsm`, hoja "Heat Map") tiene un ejemplo de esquema de colores, pero es solo inspiración visual. |
| Botón "Sugerencias IA" → diálogo con Aceptar / Editar y aceptar / Descartar | `POST /fases/{id}/riesgos/sugerencias-ia` (sin cuerpo) | **[2026-09-28]** Punto 1 del candado. Responde `{sugerencias: [{descripcion, categoria, impacto, probabilidad, referenciaNia, justificacion}], cuestionariosLeidos, cuestionariosOmitidos: [{nombreArchivo, motivo}], normasConsultadas, contextoRecortado, modelo}` **sin guardar nada**. Aceptar = `POST /fases/{id}/riesgos` con `sugeridoPorIa: true` (solo al crear; al editar se ignora y la marca queda). Tarda ~1 minuto con el modelo local: timeout largo. **409 «Consulta en curso»** si ya hay una consulta a la IA para esa sub-fase (desde el 2026-09-29: una a la vez, ver `ConsultasIaEnCurso`); **409** "Base de conocimientos vacía", **503** IA no disponible, **400** fuera de 4.3. Solo miembros (el administrador no miembro recibe 403, como en toda escritura). |
| Botón "Descargar como imagen" (recomendado, no en el mockup original) | Exportar el mapa de calor renderizado a PNG del lado del cliente, luego `POST /evidencias` con `contexto="ANALISIS_RIESGO"` | `ANALISIS_RIESGO` está reservado en el enum desde el baseline, sin usar hasta ahora. Subir esa imagen la deja disponible para el anexo del borrador del MPA (ver Figura 31). |

### Figura 32 — Muestreo: carga de población, paso 1/2 (4.2.1, vista previa y mapeo)
| Elemento | Endpoint | Notas |
|---|---|---|
| Botón "Subir Excel de población" | `POST /fases/{id}/muestreo/poblacion/vista-previa` (multipart, campo `archivo`) | **No persiste nada.** `PoblacionVistaPreviaResponse {hojas: HojaExcelDto[], hoja, filas: FilaPreviewDto[], desdeFila, hastaFila, totalFilas}` — desde el 2026-09-22 trae las hojas **visibles** del libro (`HojaExcelDto {indice, nombre}`, con `indice` = posición real en el libro, contando las ocultas) y la previsualizada. `hoja` es un parámetro opcional de esta llamada y de `POST /poblacion`: sin ella se usa la primera hoja visible; una inexistente u oculta da 400. Hay que mandar a la importación la misma que se previsualizó. `FilaPreviewDto {numeroFilaExcel (1-based), celdas: string[]}` — una tanda de 30 filas del Excel, **todas las columnas, sin ningún mapeo aplicado**. **[2026-09-24]** `desdeFila` (parámetro opcional, 1-based) pide la tanda que arranca ahí, y la respuesta la acota con `desdeFila`/`hastaFila`/`totalFilas`: antes eran 15 filas fijas y una planilla con carátula era imposible de mapear, porque la fila del encabezado no aparecía para poder elegirla. `totalFilas` cuenta el **contenido**, no los renglones que Excel dejó creados: la planilla de BEBA termina en la 472 y declara 1000. Una tanda que empieza después del final viene vacía, no es un error. **[2026-09-24]** Se aceptan `.xlsx` y `.xlsm`, y el formato se decide por el **contenido** del archivo (la firma ZIP), no por el tipo MIME que declare el cliente: el mismo `.xlsx` llega como `application/octet-stream` desde una máquina sin Excel instalado y antes se rechazaba. Un `.xls` de Excel 97-2003 da 400 diciendo cómo convertirlo. Los Excel reales de población no tienen layout fijo (filas de metadata antes del encabezado, columnas no contiguas) — por eso este paso es necesario, no es opcional. **[2026-09-22]** En `POST /poblacion`, `colNumeroFila`, `colCodigo` y `colCliente` son opcionales (sin número se usa la fila del Excel). La respuesta suma `omitidasSinSaldo [{filaExcel, numeroRegistro, cliente}]`, `filasNoDatos` (totales saltados), `saldosNegativos` y `saldosEnCero`: los clientes sin saldo se omiten, las filas que no identifican a nadie se saltan, y los saldos como texto aceptan `2.181,61` y `2,181.61`, con guion o paréntesis como negativo. |
| Campos "Fila de encabezado", "Columna Nro. fila", "Columna Código", "Columna Cliente", "Columna Saldo" | el usuario los completa mirando la vista previa cruda | **Todos los índices son 0-based** (la primera fila/columna del Excel es el índice `0`), aunque `numeroFilaExcel` en la respuesta de vista previa se muestra 1-based para lectura humana — restale 1 al armar el form, o mostrale al usuario directamente el índice 0-based y listo. `filaHeader` es el índice de la **primera fila de datos** (la fila siguiente al encabezado real), no el índice del encabezado en sí — el parser arranca a leer datos exactamente desde esa fila, inclusive. |
| Botón "Importar población" | `POST /fases/{id}/muestreo/poblacion` (multipart) | Campos: `archivo`, `nombrePoblacion` (opcional — si se omite, usa el nombre del archivo), `filaHeader`, `colNumeroFila`, `colCodigo`, `colCliente`, `colSaldo` (los 5 últimos como texto/número en el multipart, no JSON). **Reemplazo completo** — importar de nuevo borra las filas de población y de muestreo ya calculadas. También guarda el Excel original como evidencia (`contexto="POBLACION_MUESTREO"`) automáticamente, no hace falta subirlo aparte. Devuelve `PoblacionResumenResponse {poblacionNombre, totalRegistrosPoblacion, totalMontoPoblacion}`. 400 si alguna fila de datos tiene la columna de número de fila o saldo no numérica (`ArchivoInvalidoException`, con el número de fila real del Excel en el mensaje). |

### Figura 32b — Muestreo: población importada (4.2.1, resultado)
| Elemento | Endpoint | Notas |
|---|---|---|
| Encabezado (nombre de población, total registros, total monto) + tabla, al cargar | `GET /fases/{id}/muestreo/poblacion?page=0&size=N` | `PoblacionPaginadaResponse {elementos: PoblacionElementoResponse[], pagina, totalPaginas, totalElementos, poblacionNombre, totalRegistrosPoblacion, totalMontoPoblacion}`. `PoblacionElementoResponse {id, numeroFila, codigo, cliente, saldo, seleccionado}` — `seleccionado` indica si esa fila ya está marcada como partida específica. |
| Checkbox "Partida específica" por fila → confirmar selección | `POST /fases/{id}/muestreo/partidas-especificas` | Body `{poblacionElementoIds: [id1, id2, ...]}` — **reemplazo completo del conjunto seleccionado**, no un toggle individual. Mandá siempre la lista completa de ids que deberían quedar marcados (los que ya estaban + los nuevos, menos los que se desmarcaron), no solo el que cambió. **[2026-09-22]** Cambiar la selección **invalida la muestra ya ejecutada** (`ejecucion` vuelve a `null` en la Figura 33): esas filas salen de la población que se sortea. **[2026-09-24]** `GET /fases/{id}/muestreo/revision` devuelve `RevisionPoblacionDto {intervalo, materialidadEjecucion, revisados, importesSinCentavos, candidatos}` — la revisión **aritmética** de la población, que ocupa el lugar que el diseño le daba a la IA en esta sub-fase. Seis reglas: saldo ≥ intervalo, saldo ≥ materialidad de ejecución, negativos, ceros y códigos repetidos. Las dos con umbral lo toman del modelo y, si el cuestionario está incompleto, no se aplican — `intervalo` y `materialidadEjecucion` vienen en `null` para que la pantalla lo diga. `importesSinCentavos` es un **recuento**, no un motivo: como motivo marcaba 93 de 462 filas de la planilla real y ahogaba a los 11 candidatos de verdad. Se calcula al vuelo y no se guarda. **SEÑALA, no marca**: confirmar sigue siendo `POST /partidas-especificas`. Nada que ver con `candidato_ia`, que es de la IA. |
| Botón "Identificar candidatos con IA" | — | Atenuado/"Próximamente" — mismo criterio que Figura 30, sin backend todavía. |

### Figura 33 — Muestreo: configuración (4.2.2)

**[2026-09-22] Cambio de contrato, la pantalla hay que rehacerla.** El cuestionario viejo mezclaba dos muestreos distintos y pedía a mano números que la norma dice cómo derivar. Ahora el auditor toma **cuatro decisiones** (más la justificación para el papel de trabajo) y el sistema calcula el resto, mostrando cada paso. Lo que se fue: `valorMonetarioPoblacion`, `factorConfianza`, `desviacionesEsperadas`, `reduccionRiesgoPruebasControles`, `reduccionRiesgoOtrosProcedimientos`. `justificacionFactorConfianza` ahora se llama `justificacion`.

| Campo | Endpoint | Notas |
|---|---|---|
| Toda la pantalla, al cargar | `GET /fases/{id}/muestreo` | `MuestreoConfiguracionResponse {poblacionNombre, totalRegistrosPoblacion, totalMontoPoblacion, valorPartidasEspecificas, valorPoblacionSujetaAMuestreo, materialidadEjecucion, incorreccionEsperada, riesgoIncorreccionMaterial, otrosProcedimientosSustantivos, justificacion, calculo, ejecucion, version}`. Tres bloques: la **población** (los 5 primeros, solo lectura, vienen del Excel importado), el **cuestionario** (los 5 del medio, editables) y lo **derivado** (`calculo` y `ejecucion`). |
| Materialidad de ejecución, Incorrección esperada, Riesgo de incorrección material, ¿Otros procedimientos sustantivos?, Justificación → "Guardar" | `PUT /fases/{id}/muestreo` | Body `MuestreoConfiguracionRequest {materialidadEjecucion, incorreccionEsperada, riesgoIncorreccionMaterial, otrosProcedimientosSustantivos, justificacion, version}`. `materialidadEjecucion` es la que se fijó en 4.1 y debe ser > 0; `incorreccionEsperada` es monetaria y opcional (omitirla = esperar cero errores); `riesgoIncorreccionMaterial` es `"ALTO"`\|`"MODERADO"`\|`"BAJO"` y normalmente se copia de la matriz de 4.3; `otrosProcedimientosSustantivos` es un checkbox (¿hay revisión analítica u otra prueba sustantiva sobre la misma afirmación?). **400** si la incorrección esperada, ampliada por el factor de expansión, llega a la materialidad de ejecución: ahí no hay muestra posible y el mensaje lo explica. Guardar **invalida** la muestra ya ejecutada (`ejecucion` vuelve a `null`). |
| Bloque "Cómo se calcula" (solo lectura, se actualiza con cada guardado) | `calculo` del mismo `GET`/`PUT` | `CalculoMuestreoDto {riesgoAceptacionIncorrecta, factorConfiabilidad, factorExpansion, incorreccionEsperadaAjustada, intervalo, tamanoMuestra}`. Es `null` mientras falte la materialidad o el riesgo. `riesgoAceptacionIncorrecta` viene en tanto por uno (`0.0500` = 5 %). `factorExpansion` e `incorreccionEsperadaAjustada` vienen en `null` cuando no se espera ninguna incorrección, que es el caso habitual: no los muestres, esa línea no explica nada si no hay nada que ampliar. Mostralo como la cadena de la NIA 530: riesgo valorado → riesgo de aceptación incorrecta → factor → intervalo → tamaño. **El factor ya no se teclea**: sale de `-ln(riesgo)`, que es la tabla del AICPA que el auditor copiaba a mano. |
| Bloque "Muestra ejecutada" (solo lectura) | `ejecucion` del mismo `GET` | `EjecucionMuestreoDto {arranqueAleatorio, elementosSeleccionados}`. `null` si todavía no se ejecutó, o si se cambió el cuestionario, la población o las partidas específicas después — o sea: si viene, la muestra que hay corresponde a lo que muestra `calculo`, y el intervalo y el tamaño de la corrida son los de ahí, no se repiten acá. `elementosSeleccionados` (filas sorteadas, sin contar las partidas específicas) suele ser **menor** que `calculo.tamanoMuestra` (unidades monetarias): un saldo mayor al intervalo cubre varias posiciones y se examina una sola vez. `arranqueAleatorio` va en el papel de trabajo: con él y el intervalo, la muestra se reconstruye. |
| Botón "Ejecutar muestreo aleatorio" | `POST /fases/{id}/muestreo/ejecutar` | Sin body. Calcula sobre la población sujeta a muestreo y corre la selección sistemática (arranque aleatorio + recorrido por intervalo monetario). Devuelve `MuestreoElementoResponse[]` — navegá a la Figura 34 con este resultado (o volvé a pedirlo con `GET .../resultado`). **400** si falta la materialidad, falta el riesgo o no hay población importada. |

Las fórmulas, por si la pantalla las muestra: `intervalo = (materialidadEjecucion − incorreccionEsperada × factorExpansion) / factorConfiabilidad`, `tamaño = CEILING(valorPoblacionSujetaAMuestreo / intervalo)`. Sin incorrección esperada es la de siempre, `materialidadEjecucion / factorConfiabilidad`. El detalle de por qué cada factor es el que es está en `ModeloMuestreoMum` (backend), con la NIA 530 y la tabla del AICPA citadas.

Nota: las partidas específicas se marcan en la Figura 32b, no acá. Sí cambian esta pantalla: salen de `valorPoblacionSujetaAMuestreo` y entran a `valorPartidasEspecificas`, porque se examinan al 100 % y no son muestreo. Marcarlas o desmarcarlas también invalida la muestra ejecutada.

### Figura 34 — Muestreo: resultado de la muestra (4.2.3)
| Elemento | Endpoint | Notas |
|---|---|---|
| Tabla "Puntos de partida específicos" + tabla "Selección aleatoria", al cargar | `GET /fases/{id}/muestreo/resultado` | `MuestreoElementoResponse[] {id, tipo, numeroRegistro, cliente, saldo}` — `tipo` es `"PARTIDA_ESPECIFICA"` \| `"ALEATORIO"`, separá la respuesta en las dos tablas filtrando por ese campo. |
| Botón "Volver a generar" | `POST /fases/{id}/muestreo/ejecutar` (mismo endpoint que en Figura 33) | Corre una nueva selección aleatoria (las partidas específicas no cambian, son las que ya estaban marcadas). |
| Botón "Confirmar muestra" | `POST /fases/{id}/muestreo/confirmar` | Sin body. Devuelve `MuestreoElementoResponse[]`. **Solo valida que ya se ejecutó — no cambia el estado de la fase** (la fase sigue necesitando su propio `preparar`/`aprobar` por separado, ver sección 1). Es a propósito: deja la puerta abierta a que la IA ajuste las partidas específicas más adelante sin invalidar un muestreo ya "aprobado" en el sentido de fase. |

---

## 7. Fase 5 y administración

### Figura 31 — Elaboración del Memorándum de Planificación de Auditoría (5.2)
| Elemento | Endpoint | Notas |
|---|---|---|
| Link "Descargar borrador (.docx)" | `GET /fases/{id}/mpa/borrador` | Devuelve el archivo directo (`Content-Type: application/vnd.openxmlformats-officedocument.wordprocessingml.document`, `Content-Disposition: attachment`) — **no es JSON**, tratalo como blob igual que una descarga de evidencia, pero **sin** necesitar `Authorization` especial más allá del header normal (no pasa por el mecanismo de `evidencia`, se genera al vuelo). Compila datos ya cargados de fases anteriores (antecedentes, objetivos, equipo, materialidad con sus cuentas, riesgos y, desde el 2026-09-29, el **programa de auditoría de 5.1** como sección 7, con la marca «IA» y la justificación de lo aceptado de la IA; formato con la identidad visual de la U.C.B.) y dos anexos con checklist para pegar a mano: flujogramas (3.2, por ciclo) y la imagen del mapa de calor (4.3, `contexto=ANALISIS_RIESGO`) si se subieron. Las secciones sin datos cargados quedan como placeholder `(pendiente)` en vez de fallar — se puede descargar en cualquier momento, incluso con el proyecto recién creado. **Se genera al vuelo en cada llamada, no se persiste como evidencia.** |
| Botón "Subir versión final" | `POST /fases/{id}/mpa/final` (multipart, campo `archivo`) | Devuelve el mismo `MpaResponse` que el GET, **`advertencia` incluida**. El bloqueo no lo hace esta subida sino preparar la sub-fase (decisión del 2026-09-16): se pueden subir y reemplazar versiones mientras se trabaja. 409 si la sub-fase ya está `PREPARADO` o `APROBADO`. |
| Estado del MPA (¿ya se subió la versión final?) | `GET /fases/{id}/mpa` | `MpaResponse {bloqueado, fechaBloqueo, advertencia}` — 200 con `bloqueado=false` si todavía no se subió nada (nunca 404). |
| **[2026-09-22] Advertencia de fases sin empezar** | `advertencia` del mismo `GET` (y de la subida) | `AdvertenciaFasesPrevias {mensaje, fases: FaseResumenResponse[]}`, o **`null`** si no hay ninguna pendiente — preguntá por `null`, no por una lista vacía. Aparece cuando alguna sub-fase **anterior** a la 5.2 sigue en "Por iniciar" (`estado: null`). `mensaje` viene armado y se muestra tal cual; nombra hasta 3 sub-fases y de ahí en adelante las cuenta, pero `fases` trae siempre la lista completa en orden, por si querés enlazarlas. **Es un aviso, no un bloqueo**: mostralo junto al botón "Subir versión final" (o como confirmación antes de subir), pero **no deshabilites el botón** — hay razones legítimas para adelantar el MPA y el backend deja subir igual. La subida devuelve el mismo objeto, así que el aviso también vuelve después. |
| Botón "Revisión IA" | — | Atenuado/"Próximamente" — sin backend, mismo criterio que las demás integraciones de IA. |
| Checkboxes Preparado/Revisado/Aprobado del encabezado | igual que la sección 1 | No son un estado propio del MPA — son el mecanismo genérico de la fase. |

### Sub-fase 5.1 — Programa de auditoría (Figura 35) — formulario desde el 2026-09-28
Antes era "solo subida de archivos"; ahora es un CRUD de procedimientos como la matriz de 4.3, **y la subida sigue** (`POST /evidencias`, `contexto="PROGRAMA_AUDITORIA"`) para el programa en su formato original.

| Acción | Endpoint | Detalle |
|---|---|---|
| Listar | `GET /fases/{id}/procedimientos` | Solo 5.1 (400 en otra). `ProcedimientoResponse[] {id, faseId, riesgoId, riesgoDescripcion, cicloId, cicloNombre, procedimiento, asercion, responsableId, responsableNombre, referenciaPapelTrabajo, referenciaNia, sugeridoPorIa, justificacionAceptacion, creadoEn, version}`, en el orden en que se cargaron. Los nombres ya vienen resueltos; si el riesgo se borró, `riesgoId` y `riesgoDescripcion` llegan `null` (ON DELETE SET NULL). |
| Agregar | `POST /fases/{id}/procedimientos` | Body `{procedimiento (obligatorio, ≤5000), riesgoId, cicloId, asercion, responsableId, referenciaPapelTrabajo (≤20), referenciaNia (≤50), sugeridoPorIa, justificacionAceptacion}`. `riesgoId` tiene que ser un riesgo de la 4.3 **del mismo proyecto**, `cicloId` un ciclo del proyecto y `responsableId` un miembro: si no, 400 `campo: motivo`. `asercion`: `EXISTENCIA`, `OCURRENCIA`, `INTEGRIDAD`, `EXACTITUD`, `VALORACION`, `CORTE`, `CLASIFICACION`, `DERECHOS_OBLIGACIONES`, `PRESENTACION`. |
| Editar / borrar | `PUT` / `DELETE /procedimientos/{id}` | `version` para el bloqueo optimista (409). Uno ajeno o inexistente: 403. |
| "Sugerir procedimientos con IA" | `POST /fases/{id}/procedimientos/sugerencias-ia` | Punto 2 del candado. **No guarda nada.** `{sugerencias: [{riesgoId, riesgoDescripcion, procedimiento, asercion, referenciaNia, justificacion}], riesgosConsultados: [{id, descripcion}], riesgosSinConsultar, normasConsultadas, modelo}`. Consulta hasta 4 riesgos por vez —primero los que no tienen procedimientos, luego por puntuación— y hasta 4 sugerencias. ~1–2 min con el modelo local. **409 «Consulta en curso»** si ya hay una consulta a la IA para esa sub-fase (desde el 2026-09-29: una a la vez, ver `ConsultasIaEnCurso`); **409** "Sin riesgos evaluados" (matriz de 4.3 vacía) o "Base de conocimientos vacía"; **503** IA no disponible. Aceptar = `POST /fases/{id}/procedimientos` con `sugeridoPorIa: true` y `justificacionAceptacion`. |

**Justificación de la aceptación (2026-09-28, 4.3 y 5.1):** crear con `sugeridoPorIa: true` exige `justificacionAceptacion` (al menos 10 caracteres, máx. 2000) → si no, 400 `justificacionAceptacion: …`. En un elemento cargado a mano se ignora. Al editar uno de la IA, si viene la reemplaza y si no viene queda la que tenía. Se devuelve en `RiesgoResponse` y `ProcedimientoResponse`.

### Bitácora del sistema (solo ADMINISTRADOR) — pantalla nueva, 2026-09-20

No estaba en los mockups: se agregó junto con la separación de funciones. La tabla `auditoria_log`
existía desde el primer sprint y **no había forma de leerla** sin entrar a la base.

| Campo | Endpoint | Notas |
|---|---|---|
| Tabla (paginada), al cargar | `GET /auditoria?page=0&size=N` | Solo `ADMINISTRADOR` (403 para el resto). `AuditoriaLogResponse {id, usuarioId, usuarioEmail, proyectoId, accion, detalle, creadoEn}`, con forma `PagedModel`. **Viene del más reciente al más antiguo** por defecto (orden por `id` descendente); sin ese default, Postgres pagina sin `ORDER BY` y la primera página trae lo más viejo. `usuarioEmail` puede venir `null` si esa cuenta ya no existe — la fila sobrevive a lo que describe y el id queda como rastro. |
| Filtros | mismos parámetros opcionales en `GET /auditoria`: `q`, `soloAdministradores`, `accion`, `usuarioId`, `proyectoId`, `desde`, `hasta` | Se combinan con AND; los ausentes no filtran. `desde`/`hasta` van en ISO-8601 **con zona** (`2026-09-20T00:00:00-04:00`); ojo con el selector de fecha, que da medianoche: para que "hasta hoy" incluya hoy hay que mandar el fin del día. `q` busca texto parcial, sin distinguir mayúsculas, en el **nombre o el correo de quien hizo la acción** — no busca dentro del detalle. `usuarioId` es la versión exacta del mismo filtro, útil para enlazar a "todo lo de esta persona". `soloAdministradores=true` deja solo las acciones de quienes tienen hoy ese rol. |
| Nota sobre `soloAdministradores` | — | **Filtra por el rol actual, no por el que la persona tenía al ejecutar la acción**: la bitácora guarda el id del autor, no su rol de entonces. Si a alguien se le dio el rol después, sus acciones anteriores aparecen igual; si se le quitó, dejan de aparecer. Guardar el rol histórico en cada fila sería lo exacto, pero es otra migración y solo serviría hacia adelante. **Decilo en la pantalla** cuando el filtro esté activo: un resultado que se lee mal es peor que no filtrar. Los dos filtros por autor (`q` y `soloAdministradores`) excluyen las filas sin autor. |
| Desplegable de acciones | `GET /auditoria/acciones` | Array de strings con los valores que **hoy** existen en la tabla, ordenados. Se pide en vez de escribir la lista en el cliente, para que el filtro no quede corto cuando el backend registre algo nuevo. |
| Columna "Detalle" | (del mismo `AuditoriaLogResponse`) | `detalle` es el JSON crudo de la columna `JSONB` y **cambia según la acción**: `USUARIO_ROL_CAMBIADO` trae `{usuarioId, email, de, a}`; `USUARIO_CREADO`, `{usuarioId, email, rol}`; `EVIDENCIA_ELIMINADA`, `{id, usuarioId}` (el `id` es el de la evidencia); las de fase, lo que el aspecto sacó de los parámetros. Hay que traducirlo antes de mostrarlo (en el frontend, `lib/auditoria.ts`) y **no romperse con una acción desconocida**: mostrar el nombre crudo legible es mejor que esconder la fila. |

**Acciones registradas hoy:** `FASE_PREPARADA`, `FASE_APROBADA`, `FASE_OBSERVADA`, `PROYECTO_ELIMINADO`,
`EVIDENCIA_ELIMINADA` (2026-09-22), `USUARIO_CREADO`, `USUARIO_ROL_CAMBIADO`, `USUARIO_DESACTIVADO`,
`USUARIO_REACTIVADO`. `EVIDENCIA_ELIMINADA` es la única, junto con las de fase, que trae `proyectoId`
en la fila (`PROYECTO_ELIMINADO` no puede: para cuando se registra, el proyecto ya no existe).

**La bitácora es solo lectura**: no hay POST, PUT ni DELETE, a propósito. Las entradas las escribe el
backend; ningún cliente puede agregar, editar ni borrar una.

**Notificación del sistema (nueva forma):** cuando se crea, suspende, reactiva o cambia de rol a un
**administrador**, los demás administradores activos reciben una notificación con `proyectoId` y
`faseId` en `null`. Es la primera que no cuelga de un proyecto: al abrirla no hay a dónde navegar,
solo se marca como leída.

### Figura 27 — Gestión de usuarios (solo ADMINISTRADOR)
| Elemento | Endpoint | Notas |
|---|---|---|
| Tabla (paginada), al cargar | `GET /usuarios?page=0&size=N` | Exclusivo ADMINISTRADOR (gateado a nivel de `SecurityConfig`, no por `@PreAuthorize` puntual — 403 para cualquier otro rol). `UsuarioResponse {id, nombre, email, rolSistema, activo}`. Respuesta con forma `{content: [...], page: {size, number, totalElements, totalPages}}` (`PagedModel` de Spring Data, no HATEOAS). |
| Buscador (texto libre) | `GET /usuarios?q=texto` | Matchea parcial, sin distinguir mayúsculas, contra `nombre` **o** `email` (un solo campo de búsqueda, no dos). Opcional — ausente o vacío ("" o solo espacios) trae el listado completo, igual que hoy. **No resuelve acentos**: buscar "perez" no encuentra a "Pérez" — asumido a propósito, ver `NEXT_STEPS.md` si hace falta el motivo. Combina con `activo` (AND, no OR): `?q=ana&activo=true` trae solo activos que además matcheen "ana". |
| Toggle "Mostrar inactivos" | `GET /usuarios?activo=false` (o `activo=true` para solo activos; ausente trae ambos) | Ya estaba previsto en el diseño original de esta pantalla. |
| Botón "Nuevo usuario" | `POST /usuarios` | Body `UsuarioCreateRequest {nombre, email, password, rolSistema}`. `password` tiene la misma regla `@PasswordSegura` que el registro (Figura 14): 8-72 caracteres, letra + número. **Única forma de crear alguien directo con rol `ADMINISTRADOR`** — el registro público (Figura 14) siempre da `USUARIO`. |
| "Editar" por fila | `PUT /usuarios/{id}` | Body `UsuarioUpdateRequest {nombre, email, rolSistema, activo}` — actualiza los 4 campos juntos (no hay PATCH parcial). **409 si el ADMINISTRADOR logueado se edita a sí mismo** con `activo:false` o con `rolSistema` distinto de `ADMINISTRADOR` (`title: "Auto-bloqueo"`) — perdería el acceso en el acto. Sobre cualquier otra fila (incluido otro ADMINISTRADOR) funciona normal: el sistema **admite varios administradores** y uno puede suspender o degradar a otro. Cuando el afectado es administrador, la acción queda en la bitácora y **los demás administradores reciben una notificación** — conviene confirmarlo en la UI nombrando esa consecuencia. |
| "Desactivar" / "Reactivar" por fila | `DELETE /usuarios/{id}` para desactivar; `PUT /usuarios/{id}` con `activo:true` para reactivar | `DELETE` es **borrado lógico** (`activo=false`), no elimina la fila. El "Estado" de la tabla es literalmente `activo: true/false` → "Activo"/"Inactivo", **no** un estado de proceso. Un usuario desactivado no puede loguearse; sus tokens vigentes dejan de servir en el siguiente request. **409 si el ADMINISTRADOR logueado intenta desactivarse a sí mismo** (`title: "Auto-bloqueo"`) — deshabilitá o escondé el botón "Desactivar" en la fila del propio usuario logueado para no ofrecer una acción que siempre va a rechazar. |
| "Restablecer contraseña" por fila | `POST /usuarios/{id}/resetear-password` | **[2026-09-20]** Devuelve `{password}` **en claro, una sola vez**: el backend la genera, la marca como temporal y no la vuelve a mostrar (de la base solo sale el hash). Mostrala en un diálogo que **no se pueda cerrar por accidente** y decí ahí mismo que si se pierde hay que generar otra. Existe porque no hay correo, así que no hay "olvidé mi contraseña": el administrador se la entrega a la persona por fuera del sistema. Efectos: cierra las sesiones abiertas del afectado, queda en la bitácora (sin la contraseña) y le llega una notificación. **409 (`title: "Auto-bloqueo"`) sobre la propia cuenta** — deshabilitá el botón en la fila propia. La respuesta de `/usuarios` trae `passwordTemporal: boolean`, útil para etiquetar a quien todavía no definió la suya. |

---

## 8. Lo que todavía no existe (no construir la UI asumiendo que sí)

| Función | Dónde aparecería en los mockups | Estado |
|---|---|---|
| Sugerencias de riesgos por IA | Figura 30 | Diseñado (`HANDOFF.md` §7), sin implementar — bloqueado por el método de pago de Gemini. |
| Identificar candidatos de muestreo por IA | Figura 32b | Ídem. |
| Revisión del MPA por IA | Figura 31 | Ídem. |
| Notificación de invitación con botones de acción integrados | Figura 15 | La invitación en sí existe (§3.2); lo que falta es que `Notificacion` traiga un id de invitación estructurado — hoy hay que cruzar dos endpoints a mano en el frontend. |
| Despliegue real a GCS (`sad-ucb.storage.tipo=gcs`) | — | El código existe (`GcsStorageService`) pero nunca se probó contra un bucket real — no hay cuenta de GCP todavía. Todo el almacenamiento hoy es local (`sad-ucb.storage.tipo=local`, por defecto). |
| Notificaciones por correo (solo in-app hoy) | — | No decidido si hace falta — implicaría proveedor SMTP. |

---

## 9. Referencia rápida — todos los endpoints

| Método | Path | Pantalla(s) | Rol |
|---|---|---|---|
| POST | `/auth/register` | 14 | público |
| POST | `/auth/login` | 13 | público |
| POST | `/auth/refresh` | — | público (requiere refresh token válido) |
| POST | `/auth/logout` | — | autenticado |
| GET | `/auth/me` | — | autenticado |
| GET | `/usuarios?q=&activo=` (ambos opcionales) | 27 | ADMINISTRADOR |
| POST | `/usuarios` | 27 | ADMINISTRADOR |
| PUT | `/usuarios/{id}` | 27 | ADMINISTRADOR |
| DELETE | `/usuarios/{id}` | 27 | ADMINISTRADOR. 409 auto-bloqueo sobre la propia cuenta |
| POST | `/usuarios/{id}/resetear-password` | 27 | ADMINISTRADOR. 409 sobre la propia cuenta |
| GET | `/dashboard` | 15, 20 | autenticado |
| GET | `/proyectos?q=&estado=&periodo=` (los tres opcionales) | 19 | autenticado (autoscoped) |
| GET | `/proyectos/periodos` | 19 | autenticado (autoscoped) |
| POST | `/proyectos` | 16 | autenticado |
| GET | `/proyectos/{id}` | 17 | miembro |
| PUT | `/proyectos/{id}` | — | miembro |
| DELETE | `/proyectos/{id}` | — | revisor. Borrado físico, sin pantalla propia en los mockups todavía. **409 si el proyecto tiene alguna fase `APROBADO`** (`title: "Proyecto con fases aprobadas"`) — es trabajo terminado y calificado, no se borra; el borrado queda para proyectos creados por error o de prueba. |
| GET | `/proyectos/{id}/fases` | 17 | miembro |
| GET | `/proyectos/{id}/miembros` | 27-símil | miembro |
| POST | `/proyectos/{id}/miembros` | — | miembro |
| PUT | `/proyectos/{id}/miembros/{usuarioId}` | — | miembro |
| DELETE | `/proyectos/{id}/miembros/{usuarioId}` | 17 ("Salir") | miembro |
| POST | `/proyectos/{id}/invitaciones` | 16 | miembro |
| GET | `/proyectos/{id}/invitaciones` | — | miembro |
| GET | `/invitaciones` | 15 | autenticado (autoscoped) |
| POST | `/invitaciones/{id}/aceptar` | 15 | el invitado |
| POST | `/invitaciones/{id}/rechazar` | 15 | el invitado |
| GET | `/notificaciones` | 15 | autenticado (autoscoped) |
| PATCH | `/notificaciones/{id}/leer` | 15 | dueño de la notificación |
| GET | `/fases/{id}` | todas las de fase | miembro de la fase |
| GET | `/fases/{id}/historial` | todas las de fase | miembro de la fase |
| POST | `/fases/{id}/preparar` | todas las de fase | operativo de la fase |
| POST | `/fases/{id}/retirar` | todas las de fase | operativo de la fase |
| POST | `/fases/{id}/aprobar` | todas las de fase | revisor de la fase |
| POST | `/fases/{id}/observar` | todas las de fase | revisor de la fase |
| GET/PUT | `/fases/{id}/entorno-externo` | 21 | miembro de la fase |
| GET/PUT | `/fases/{id}/naturaleza-entidad` | 22 | miembro de la fase |
| GET/PUT | `/fases/{id}/alcance-objetivo` | 23 | miembro de la fase |
| GET/PUT | `/fases/{id}/tiempo-recurso` | 24 | miembro de la fase |
| GET/PUT | `/fases/{id}/materialidad` | 29 | miembro de la fase |
| GET/POST | `/fases/{id}/riesgos` | 30 | miembro de la fase |
| PUT/DELETE | `/riesgos/{id}` | 30 | miembro de la fase |
| GET | `/fases/{id}/riesgos/mapa-calor` | 30 | miembro de la fase |
| POST | `/fases/{id}/riesgos/sugerencias-ia` | 30 | miembro de la fase |
| GET/POST/PUT | `/proyectos/{id}/ciclos`, `/ciclos/{id}` | 25, 26 | miembro |
| DELETE | `/ciclos/{id}` | 25, 26 | miembro |
| POST | `/evidencias` | 25, 26, 29, 30 | miembro de la fase |
| GET | `/proyectos/{id}/evidencias?contexto=&cicloId=&faseId=` (los tres opcionales) | 25, 26 | miembro |
| GET | `/evidencias/{id}/download` | 25, 26 | miembro de la evidencia |
| DELETE | `/evidencias/{id}` | 25, 26 | miembro **y autor** de la evidencia (2026-09-22) |
| POST | `/fases/{id}/muestreo/poblacion/vista-previa` | 32 | miembro de la fase |
| POST | `/fases/{id}/muestreo/poblacion` | 32 | miembro de la fase |
| GET | `/fases/{id}/muestreo/poblacion` | 32b | miembro de la fase |
| POST | `/fases/{id}/muestreo/partidas-especificas` | 32b | miembro de la fase |
| GET/PUT | `/fases/{id}/muestreo` | 33 | miembro de la fase |
| POST | `/fases/{id}/muestreo/ejecutar` | 33, 34 | miembro de la fase |
| GET | `/fases/{id}/muestreo/resultado` | 34 | miembro de la fase |
| POST | `/fases/{id}/muestreo/confirmar` | 34 | miembro de la fase |
| GET | `/fases/{id}/mpa` | 31 | miembro de la fase |
| GET | `/fases/{id}/mpa/borrador` | 31 | miembro de la fase |
| POST | `/fases/{id}/mpa/final` | 31 | miembro de la fase |
| GET/POST | `/proyectos/{id}/hallazgos` | 17 (botón) | miembro |
| PUT/DELETE | `/hallazgos/{id}` | — | miembro |
| GET/POST | `/proyectos/{id}/evaluaciones` | — (sin pantalla en el mockup) | miembro (GET) / revisor (POST) |
| GET | `/diccionario` | 18 | autenticado |
| POST/DELETE | `/diccionario`, `/diccionario/{id}` | 18 | ADMINISTRADOR |
| GET | `/diccionario/{id}/download` | 18 | autenticado |

---

*Generado el 2026-09-03 a partir del código real (DTOs, controllers, validaciones) y de las 22 pantallas del canvas de mockups. Ante cualquier duda de contrato, `GET /v3/api-docs` con la app corriendo es la fuente de verdad — este documento puede quedar desactualizado si el backend cambia después de esta fecha.*
