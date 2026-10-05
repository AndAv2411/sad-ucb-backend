# SAD-UCB — Documento de contexto y hand-off para desarrollo del backend

> **Cómo usar este documento:** pégalo completo como primer mensaje en Claude Code, o guárdalo en la raíz del repositorio del backend como `HANDOFF.md` y dile a Claude Code que lo lea. Contiene todo el contexto acumulado del proyecto: negocio, arquitectura, base de datos, reglas de dominio, inventario de endpoints, plan de trabajo y decisiones ya cerradas que **no deben re-litigarse**.
>
> **Fecha de emisión:** 18 de agosto de 2026
> **Estado del proyecto:** diseño de base de datos FINAL y validado. Listo para iniciar implementación del backend.

---

## 1. Identificación del proyecto

| Campo | Valor |
|---|---|
| **Título** | Plataforma Web de Gestión de la Planificación de Auditoría Financiera con asistencia basada en IA y RAG, para la Carrera de Contaduría Pública de la UCB |
| **Nombre corto** | SAD-UCB (Sistema de Auditoría Digital UCB) |
| **Autor** | Andrés Mauricio Avilés Camacho |
| **Carrera** | Ingeniería de Sistemas — Universidad Católica Boliviana "San Pablo", La Paz |
| **Modalidad** | Trabajo Dirigido |
| **Tutor académico** | MSc. Ángel Ávila Maceda |
| **Tutor institución** | Dr. Javier A. Mendoza Elías |
| **Panelista** | Ing. Mauricio Medrano |
| **Equipo de desarrollo** | 1 persona (el autor) |

### Calendario

- **Primer semestre (análisis y diseño):** COMPLETADO y aprobado en defensa.
- **Segundo semestre (implementación):** julio – noviembre 2026.
- **Tiempo restante al emitir este documento:** ~14 semanas.

Esta restricción de tiempo y de recursos humanos (una sola persona) es la razón principal detrás de varias decisiones de arquitectura: monolito modular en vez de microservicios, subida de archivos en vez de formularios complejos, y alcance limitado de la IA a dos puntos concretos.

### Problema que resuelve

La Carrera de Contaduría Pública depende de **Auditool**, software comercial caro con licencias en dólares, para que los estudiantes practiquen planificación de auditoría. SAD-UCB lo reemplaza con una plataforma propia, gratuita para la universidad, que además incorpora un asistente de IA con RAG basado en las **NIA** (Normas Internacionales de Auditoría).

El sistema tiene un **propósito pedagógico**, no productivo: es una herramienta de enseñanza donde estudiantes practican el proceso de planificación de auditoría bajo la supervisión de un docente. Esto tiene consecuencias directas en el diseño (ver "candado pedagógico" y "evaluación académica").

---

## 2. Stack tecnológico

### Decidido y cerrado

| Componente | Tecnología |
|---|---|
| **Backend** | Java 21 + Spring Boot — monolito modular, arquitectura **en capas** (Controllers → Services → Repositories → BD) |
| **Frontend** | Vue.js |
| **Servicio de IA** | Microservicio separado: Python + FastAPI + LangChain (desacoplado, comunicación por HTTP interno) |
| **Base de datos** | PostgreSQL 18 en Google Cloud SQL (edición Enterprise) + extensión **pgvector** |
| **Almacenamiento de archivos** | Google Cloud Storage (GCS) |
| **Despliegue** | Google Cloud Run |
| **Modelo de IA** | Gemini (ver nota de versión abajo) |
| **Repositorios** | 3 separados: backend, frontend, servicio de IA |
| **Costo estimado producción** | ~$70–95 USD/mes |

### ⚠️ Dos actualizaciones de versión que debes considerar (verificadas en agosto 2026)

**1. Spring Boot: usar 4.1.x, no 3.5.x.**
Spring Boot 3.5.16 (25 de junio de 2026) fue **la última release OSS de la línea 3.5**; esa generación ya no recibe parches gratuitos. La versión estable actual es **Spring Boot 4.1.0** (10 de junio de 2026), construida sobre Spring Framework 7, que requiere Java 17 como mínimo y es compatible hasta Java 26 — por lo tanto **Java 21 funciona sin problema**. Para un proyecto que recién arranca y será evaluado en noviembre, arrancar en 4.1.x evita empezar con una base sin soporte. Ten en cuenta que Spring Boot 4 trae cambios de migración relevantes (Jackson 3, modularización de jars, null-safety con JSpecify), así que los tutoriales de 3.x no aplican al pie de la letra.

**2. Gemini: saltar directo a la generación 3.x.**
El plan original (Gemini 2.5 Flash, migrando después a 3.1 Flash-Lite) ya no conviene: `gemini-2.5-flash` tiene fecha de apagado el **16 de octubre de 2026**, justo en medio de tu ventana de implementación, y hay reportes de errores anticipados. Arranca directamente en `gemini-3.1-flash-lite` (lanzado 7 de mayo de 2026, apagado no antes del 7 de mayo de 2027) o en `gemini-3.5-flash-lite`, que ya está en GA y es más nuevo. Así evitas una migración forzada a mitad del proyecto.

**Recomendación de implementación:** no hardcodees el nombre del modelo. Ponlo en variable de entorno (`GEMINI_MODEL`) en el microservicio de IA, para poder cambiarlo sin redesplegar código.

---

## 3. Arquitectura general

```
┌─────────────────┐
│   Vue.js SPA    │  (repo 1)
└────────┬────────┘
         │ HTTPS / REST + JWT
         ▼
┌─────────────────────────────────────────┐
│  Spring Boot — Monolito modular (repo 2)│
│  ┌───────────────────────────────────┐  │
│  │ Controllers (REST)                │  │
│  ├───────────────────────────────────┤  │
│  │ Services (lógica de negocio)      │  │
│  ├───────────────────────────────────┤  │
│  │ Repositories (Spring Data JPA)    │  │
│  └───────────────────────────────────┘  │
└──────┬───────────────────┬──────────────┘
       │ JDBC              │ HTTP interno
       ▼                   ▼
┌──────────────┐   ┌───────────────────────┐
│ PostgreSQL 18│   │ FastAPI + LangChain   │ (repo 3)
│  + pgvector  │◄──┤ Servicio de IA (RAG)  │
│ (Cloud SQL)  │   └──────────┬────────────┘
└──────────────┘              │
       ▲                      ▼
       │              ┌───────────────┐
┌──────┴───────┐      │  Gemini API   │
│ Google Cloud │      └───────────────┘
│   Storage    │
└──────────────┘
```

### Propiedad de tablas (importante para evitar conflictos de escritura)

Ambos servicios comparten la misma base de datos. Para evitar corrupción y condiciones de carrera, cada tabla tiene **un solo servicio escritor**:

| Tabla | Escribe | Lee |
|---|---|---|
| `nia_fragmento` (embeddings) | **Servicio Python** (indexación y retrieval). Única excepción: el `ON DELETE CASCADE` de `documento_id` (V17) borra los fragmentos cuando Spring elimina el documento del diccionario | Solo Python |
| `rag_consulta_log` | **Spring Boot** (registra la consulta al recibir la respuesta) | Spring Boot |
| Las otras 26 tablas | **Spring Boot** | Spring Boot |

Consecuencia práctica y muy conveniente: **el backend Java nunca necesita mapear el tipo `vector` de pgvector**. No hace falta ninguna dependencia especial de Hibernate para vectores. Esa complejidad vive íntegramente en el servicio Python.

---

## 4. Modelo de dominio: las 5 fases

El proceso de planificación de auditoría se divide en 5 fases padre con sub-fases:

| Código | Nombre | Tipo de contenido |
|---|---|---|
| **1** | Conocimiento y comprensión de la entidad | (fase padre) |
| 1.1 | Entorno externo | Formulario + lista de competidores. **[ACTUALIZACIÓN — 2026-09-19]** El formulario distingue **marco regulatorio** (leyes y entes que rigen a la entidad: ASFI, Ley 393, SIN) de **marco normativo** (bajo qué normas se preparan los estados financieros —NIIF— y se auditan —NIA—); eran un solo campo hasta la migración `V20`, que renombró la columna y agregó el segundo junto con `objetivos_estrategias`. Los dos marcos llenan el numeral 10 del borrador del MPA, que antes nacía siempre con `[Completar]` |
| 1.2 | Naturaleza de la entidad | Formulario (el bloque propio de análisis de riesgo se quitó el 2026-09-22: lo que se adjunte va a los documentos de respaldo, ver §9) |
| **2** | Alcance y objetivos | (fase padre) |
| 2.1 | Alcance y objetivos | Formulario + equipo del encargo |
| 2.2 | Tiempo y recursos | Formulario + sucursales + entregables |
| **3** | Análisis de control interno | (fase padre) |
| 3.1 | Cuestionarios de control interno | **Solo subida de archivos** |
| 3.2 | Flujogramas | **Solo subida de archivos** |
| **4** | Análisis de riesgos y materialidad | (fase padre) |
| 4.1 | Cálculo de materialidad | Formulario + cálculo + subida de EEFF |
| 4.2 | Muestreo de auditoría | Varios muestreos por sub-fase, cada uno en 3 pasos (población → sorteo → resultado). **[ACTUALIZACIÓN 2026-09-30, V39]** aleatorio simple de registros con semilla, como IDEA |
| 4.3 | Evaluación de riesgos | Matriz de riesgos + sugerencias IA + mapa de calor + modelo de riesgo de auditoría (RI × RC → RIM → RD) |
| **5** | Elaboración del MPA | Descarga de borrador + subida de final + programas de auditoría |

> **[ACTUALIZACIÓN 2026-09-30] La fase 5 tiene tres sub-fases y el proyecto 12 (V36)**, a pedido de auditoría tras
> la presentación: **5.1 Asuntos clave de auditoría** (nueva; todavía sin formulario, será parecida a los hallazgos),
> **5.2 Memorando de Planificación de Auditoría General (MPA)** (la 5.2 de siempre, renombrada) y **5.3 Planificación
> detallada** (el programa de auditoría, que era la 5.1). Donde este documento dice "5.1" hablando del programa o del
> punto 2 de la IA, hoy es la 5.3. Los proyectos que existían recibieron la 5.1 nueva en «Por iniciar», y los que
> estaban TERMINADO pasaron a EN_PROCESO.

### 🔑 Seeding de fases al crear un proyecto

**Al crear un proyecto, el backend debe insertar automáticamente 10 filas en la tabla `fase`:**

`1.1`, `1.2`, `2.1`, `2.2`, `3.1`, `3.2`, `4.1`, `4.2`, `4.3`, `5`

Todas nacen con `estado = NULL` (= "Por iniciar"). Las fases padre (1, 2, 3, 4) **no son filas** en la tabla: son la agrupación lógica dada por la columna `fase_padre`. La fase 5 no tiene sub-fases, por eso su código es simplemente `'5'` con `fase_padre = 5`.

Este seeding debe ser transaccional junto con la creación del proyecto. Si falla, se revierte todo.

---

## 5. RBAC dinámico (crítico — no es el RBAC típico de Spring Security)

**El rol de un usuario NO es global: depende del proyecto.** Un mismo usuario puede ser `SENIOR` en el Proyecto 1 y `GERENTE` en el Proyecto 2. Esto simula la realidad de las firmas de auditoría, donde una persona rota de posición según el encargo.

### Dos niveles de rol

**Nivel sistema** (columna `usuario.rol_sistema`):
- `ADMINISTRADOR` — gestiona usuarios y el diccionario, y lee la bitácora. Ve todos los proyectos, **en modo lectura**.
- `USUARIO` — usuario normal.

> **[ACTUALIZACIÓN — 2026-09-20] El rol se llamaba `SUPERADMIN` y podía todo en todos los proyectos.** Dos cambios, con su motivo:
>
> 1. **Se renombró a `ADMINISTRADOR`** (migración `V21`). "Superadmin" prometía más de lo que el rol debe ser: administra el sistema, no manda sobre el trabajo de auditoría.
> 2. **Separación de funciones.** Antes, `ProyectoSecurity` le concedía `esMiembro`/`esRevisor`/`esOperativo` en *cualquier* proyecto sin ser miembro: podía preparar y aprobar las 11 sub-fases él solo. Eso contradice lo que el sistema les exige a sus usuarios (quien prepara no aprueba) y es el primer hallazgo que un auditor de TI escribiría sobre este software. Hoy su pase libre **solo vale para peticiones GET** (`ProyectoSecurity.bypassDeLectura`, resuelto en un único método para que cubra también los endpoints futuros). Si tiene que trabajar en un proyecto, que lo inviten como miembro y quede registrado.
>
> **La única excepción** es `DELETE /proyectos/{id}`, escrita a la vista en el `@PreAuthorize` del endpoint: borrar un proyecto creado por error es administración, no trabajo de auditoría, y ya estaba auditada.
>
> **Puede haber varios administradores, y conviene.** Uno solo es un punto de falla y el rescate de `AdminBootstrapRunner` exige reiniciar el servidor (en un despliegue gestionado, un redeploy). Un administrador puede delegar el rol y suspender a otro: ISO/IEC 27001 A.8.2 y NIST SP 800-53 AC-2/AC-6 no piden jerarquías entre administradores, piden controles alrededor del privilegio. Acá esos controles son: la acción es reversible (`activo = false`, no borrado), nadie puede dejarse a sí mismo afuera (`AutoBloqueoAdministradorException`), siempre queda al menos uno activo, **todo queda en la bitácora** y **los demás administradores reciben un aviso** cuando la administración cambia de manos.

### Bitácora (`auditoria_log`)

Escribe el sistema, nunca un cliente. Dos caminos:

- **`@Auditable`** (aspecto) para las acciones de fase y proyecto. Serializa **solo escalares**; cualquier objeto se reemplaza por el nombre de su tipo. No es purismo: hasta el 2026-09-20 hacía `toString()` de cada parámetro, así que anotar un método que recibiera un DTO con contraseña la habría escrito en la tabla.
- **`AuditoriaService.registrar`** para la administración de usuarios (`USUARIO_CREADO`, `USUARIO_ROL_CAMBIADO`, `USUARIO_DESACTIVADO`, `USUARIO_REACTIVADO`, y desde el 2026-09-20 `USUARIO_PASSWORD_RESETEADO` y `USUARIO_PASSWORD_DEFINIDA`). Se hace explícito por dos motivos: el request del alta **trae la contraseña**, y el rol *anterior* solo se puede contar leyéndolo antes de escribir, cosa que un `@AfterReturning` no puede. Las dos últimas van en pareja a propósito: registrar que a alguien le restablecieron la contraseña y no registrar nunca que la definió deja el incidente abierto en el registro (A.8.16 pide monitorear la secuencia, no un extremo).

Se lee con `GET /api/v1/auditoria` (solo `ADMINISTRADOR`, paginado, más reciente primero, filtrable por usuario, acción, proyecto y rango de fechas). Es **solo lectura**: no hay alta, edición ni borrado.

> **Limitación declarada:** la bitácora la escribe la aplicación sobre su propia base, así que quien tenga acceso directo a Postgres podría alterarla. NIST SP 800-53 AU-9 pediría registros a prueba de manipulación (append-only, firmados o replicados fuera del sistema). Para el alcance académico de este trabajo se asume, y se deja dicho en vez de omitirlo.

**Nivel proyecto** (columna `proyecto_miembro.rol`):

| Rol | Grupo | Puede |
|---|---|---|
| `GERENTE` | Revisor | Aprobar / observar fases |
| `SUPERVISOR` | Revisor | Aprobar / observar fases |
| `SENIOR` | Operativo | Llenar contenido, marcar como preparado |
| `JUNIOR` | Operativo | Llenar contenido, marcar como preparado |

> **Nota sobre el mockup:** la pantalla "Nuevo proyecto" agrupa visualmente a "Revisores" sin distinguir Gerente de Supervisor. Esto está **confirmado como una simplificación de UI**: al agregar cada persona se elige específicamente Gerente o Supervisor. El enum de 4 roles se mantiene íntegro en la base de datos.

### Implementación recomendada

No uses `@PreAuthorize("hasRole('SENIOR')")` — eso asume roles globales y no funciona aquí. Usa un bean de seguridad personalizado consultado por expresión:

```java
@PreAuthorize("@proyectoSecurity.esRevisor(#proyectoId, authentication)")
@PreAuthorize("@proyectoSecurity.esOperativo(#proyectoId, authentication)")
@PreAuthorize("@proyectoSecurity.esMiembro(#proyectoId, authentication)")
```

El bean `proyectoSecurity` consulta `proyecto_miembro` para el usuario autenticado y el proyecto en cuestión. Para endpoints que reciben `faseId` en vez de `proyectoId`, el bean debe resolver el proyecto a partir de la fase. Cachear esta consulta (Caffeine, TTL corto) es recomendable porque se ejecutará en casi todos los endpoints.

---

## 6. Máquina de estados de fase (LA regla de negocio más importante)

> **[ACTUALIZACIÓN 2026-09-30] Tres firmas y rol SOCIO (V37)**, a pedido de auditoría. Estados: `NULL`/`OBSERVADO`
> → `PREPARADO` (elaborado; **cualquier miembro**) → `REVISADO` (GERENTE/SUPERVISOR; bloquea el contenido) →
> `APROBADO` (**SOCIO**; terminal). Vueltas atrás: `retirar` (PREPARADO → previo, cualquier miembro),
> `deshacer-revision` (REVISADO → PREPARADO, revisor) y `observar` (PREPARADO/REVISADO → OBSERVADO, revisor o socio).
> Quien elaboró puede revisar: la separación la sostiene el registro de quién firmó cada paso (columnas
> `preparado_*`, `revisado_*`, `aprobado_*`, `observado_*`, y el historial con el nombre). Lo aprobado antes de V37
> quedó con `aprobado_por = revisado_por`. Dirección del encargo (revisores + socio): observar, recordatorio,
> evaluaciones, cambiar roles, borrar el proyecto. Ya no se exige conservar un operativo en el equipo; sí un revisor.
> Lo de abajo describe el modelo anterior.
>
> **[ACTUALIZACIÓN 2026-09-30] Estado `EN_PROCESO` (V41)**, pedido del autor. `NULL` sigue siendo "Por iniciar"; el
> primer guardado de contenido la pasa a `EN_PROCESO` (`FaseService.registrarEdicion`, que reemplaza a
> `validarNoAprobada` en todas las escrituras de contenido y escribe en el historial quién la empezó; en la misma
> transacción que el guardado). `OBSERVADO` no cambia al guardar. Se prepara desde `NULL`, `EN_PROCESO` u `OBSERVADO`;
> `retirar` sin observación vuelve a `EN_PROCESO`. El recordatorio cuenta `EN_PROCESO`; el MPA se bloquea solo desde
> `PREPARADO`. Las sugerencias de IA siguen usando `validarNoAprobada` (no guardan nada). V41 pasó a `EN_PROCESO` las
> sub-fases `NULL` que ya tenían contenido.
>
> **[ACTUALIZACIÓN 2026-09-30] El SOCIO también revisa** (pedido del autor). `revisar` y `deshacer-revision` piden
> `ProyectoSecurity.puedeRevisarFase` (gerente, supervisor o socio; `RolProyecto.puedeRevisar`). «Espera tu revisión»
> va a los revisores de oficio y, si el proyecto no tiene, al socio. `validarBalanceMinimo` protege al último que puede
> revisar (gerente, supervisor o socio), no al último gerente o supervisor. El socio que revisa puede aprobar la misma
> sub-fase: las dos firmas quedan a su nombre, a la vista, igual que quien elabora y revisa.

### Los 3 estados

`fase.estado` es un enum **nullable** con exactamente tres valores: `PREPARADO`, `APROBADO`, `OBSERVADO`.

**`NULL` significa "Por iniciar".** No es un cuarto valor del enum — es la ausencia de estado. Esta decisión fue tomada deliberadamente para cumplir al pie de la letra el requisito del director ("las categorías de estado deben ser preparado, aprobado, observado") sin perder la capacidad de distinguir una fase no empezada.

### Transiciones válidas

```
NULL (Por iniciar)
   │
   │ [operativo marca checkbox "Preparado"]
   ▼
PREPARADO ──────────────────────┐
   │                            │
   │ [revisor aprueba]          │ [revisor observa + comentario]
   ▼                            ▼
APROBADO                    OBSERVADO
(desbloquea                     │
 siguiente fase)                │ [operativo corrige y re-envía]
                                └──► PREPARADO
```

Reglas duras a implementar en el `FaseService`:

1. **Solo un rol operativo** (`SENIOR`/`JUNIOR`) puede pasar `NULL → PREPARADO` y `OBSERVADO → PREPARADO`.
2. **Solo un rol revisor** (`GERENTE`/`SUPERVISOR`) puede pasar `PREPARADO → APROBADO` u `OBSERVADO`.
   **[ACTUALIZACIÓN 2026-09-22]:** además, el **operativo** puede **retirar de revisión** una sub-fase `PREPARADO` (`POST /fases/{id}/retirar`), para deshacer un "preparar" por error sin que un revisor tenga que observarla. Vuelve al estado que tenía: `OBSERVADO` si venía de una observación (el comentario sigue a la vista), `NULL` si no. El destino se deriva de `comentario_observacion`, que preparar nunca borra. En `fase_historial` queda con `retirada = true` (V25), para no confundirlo con una observación real, y en la bitácora como `FASE_RETIRADA`. Avisa a los revisores. **No** sirve para salir de `APROBADO`: la regla 4 sigue igual.
3. **`OBSERVADO` exige comentario obligatorio** (`comentario_observacion` no puede ser nulo ni vacío). Es el rollback: la fase vuelve a corrección.
4. **Una fase `APROBADO` es de solo lectura.** Todos los endpoints de escritura de contenido de esa fase deben rechazar con `409 Conflict`. ~~(Excepción a definir: ¿puede un revisor "desaprobar"? Ver sección de puntos abiertos.)~~ **[ACTUALIZACIÓN — Sprint 3, 2026-08-20, decisión confirmada del usuario]:** No. `APROBADO` es un estado **terminal**, no existe endpoint para desaprobar. Ver `NEXT_STEPS.md` (tabla de decisiones, Sprint 3) y punto 4 de la sección 14 más abajo.
5. ~~**Desbloqueo secuencial:** la fase N+1 solo se puede editar si la fase N está `APROBADO`. El orden es el de la columna `orden`.~~ **[ACTUALIZACIÓN — Sprint 3, 2026-08-20, decisión confirmada del usuario]:** Esta regla se **eliminó por completo**, a pedido explícito de los usuarios operativos para que el flujo no sea burocrático. Cualquier sub-fase se puede preparar en cualquier momento, sin importar el estado de las anteriores. La columna `orden` quedó solo como referencia visual para el frontend; el backend ya no la usa para bloquear nada. Es una desviación deliberada de esta regla tal como estaba escrita originalmente, no un descuido — ver `NEXT_STEPS.md` para el detalle completo.
6. **Toda transición escribe una fila en `fase_historial`** (append-only, nunca se actualiza ni borra) y una en `auditoria_log`.
7. **Toda transición genera notificaciones** a los usuarios relevantes: al preparar → notificar a revisores del proyecto; al aprobar/observar → notificar a operativos.

> **Nota de continuidad (agregada 2026-08-25):** los puntos 4 y 5 de arriba fueron modificados después de la emisión original de este documento (18 de agosto). Si estás retomando el proyecto y solo leíste este archivo, andá primero a la tabla de "Decisiones tomadas durante el desarrollo" en `NEXT_STEPS.md` antes de asumir que la letra de esta sección sigue vigente tal cual.

### Mapeo estado → etiqueta de UI

Este mapeo es responsabilidad del backend (devolverlo en el DTO) o del frontend, pero debe ser consistente:

| `fase.estado` | Etiqueta mostrada al usuario |
|---|---|
| `NULL` | "Por iniciar" |
| `PREPARADO` | "En revisión" |
| `APROBADO` | "Aprobado" |
| `OBSERVADO` | "Observado" |

El mockup de la página principal del proyecto muestra "En revisión" — es una fase en estado `PREPARADO` vista desde la perspectiva del revisor.

### Estado del proyecto (campo separado)

`proyecto.estado` es un campo **agregado y distinto**, con 4 valores: `POR_INICIAR`, `EN_PROCESO`, `EN_REVISION`, `TERMINADO`. Se recalcula y persiste cada vez que cambia el estado de alguna de sus fases (no se calcula en cada consulta, por rendimiento del dashboard, que muestra contadores por estado).

Regla sugerida de derivación (confirmar con tutor):
- Todas las fases `NULL` → `POR_INICIAR`
- Todas las fases `APROBADO` → `TERMINADO`
- Alguna fase en `PREPARADO` → `EN_REVISION`
- En cualquier otro caso → `EN_PROCESO`

---

## 7. Integración con IA: el "candado pedagógico"

La IA interviene en **exactamente dos puntos**. No agregues más sin autorización — es una restricción de diseño aprobada en defensa, no una limitación técnica.

### Punto 1 — Sugerencia de riesgos (fase 4.3)

El usuario presiona "Sugerencias de riesgos IA". El backend arma el contexto con:
- Cuestionarios de control interno de la fase 3.1 (los archivos subidos)
- Perfil de la empresa (datos de las fases 1.1 y 1.2)
- NIA indexadas (recuperadas por similitud vectorial en el servicio Python)

La IA devuelve riesgos sugeridos, que se insertan en la tabla `riesgo` con `sugerido_por_ia = TRUE` y, cuando corresponda, `referencia_nia` poblada.

> **[ACTUALIZACIÓN 2026-09-28] Implementado.** `POST /api/v1/fases/{id}/riesgos/sugerencias-ia` (solo 4.3) **no inserta nada**: devuelve las sugerencias, y la que el usuario acepta entra por `POST /fases/{id}/riesgos` con `sugeridoPorIa: true` (solo cuenta al crear; al editar se ignora y el riesgo conserva la marca). Así lo pide el caso de uso: «solo los riesgos que el miembro acepta se guardan». Detalles:
>
> - **Contexto:** perfil de 1.1 y 1.2, y el texto de los cuestionarios de 3.1 (evidencias `CUESTIONARIO_CI`, las 10 más recientes). El texto lo extrae el servicio de IA (`POST /ia/extraer-texto`: PDF, `.docx` y `.xlsx`), para no tener un segundo lector de PDF en Java; una imagen o un archivo ilegible no corta la consulta, se informa en `cuestionariosOmitidos` con su motivo.
> - **Enmascarado** (`shared/ia/Enmascarador`): razón social de la entidad —entera y sin sufijo societario—, competidores de 1.1, equipo del encargo de 2.1 y miembros del proyecto pasan a `ENTIDAD_01`, `COMPETIDOR_01`, `PERSONA_01`… antes de salir, y se restituyen en la respuesta. Los cuestionarios viajan con el nombre de su ciclo, no el del archivo. Límite conocido: un nombre que solo aparece en texto libre (sin estar en ningún campo) no se reconoce.
> - **Registro:** cada consulta va a `rag_consulta_log` (`SUGERENCIA_RIESGO`) **enmascarada**, con el prompt que vio el modelo y su respuesta cruda.
> - **Errores:** 409 «Base de conocimientos vacía» si ningún documento del diccionario está `INDEXADO` (se comprueba antes de leer archivos); 503 si la IA no está; 400 fuera de 4.3.
> - **En el servicio de IA:** recuperación por trozos del contexto (8 consultas máx., 5 fragmentos, máx. 2 por norma), prompt acotado a 4.096 tokens, y la respuesta se **depura**: impacto y probabilidad al rango 1–5, largos al de las columnas, riesgos repetidos (también con otras palabras) fuera, y **una NIA que no estaba entre los fragmentos recuperados se borra de la cita**.

### Punto 2 — Sugerencia de procedimientos (fase 5.1)

> **[ACTUALIZACIÓN 2026-09-24] El punto 2 se mudó de 4.2 a 5.1.** Antes decía: *"Tras subir el Excel de población, la IA analiza los registros y sugiere candidatos a partidas específicas (`poblacion_elemento.candidato_ia`)"*. Se cambió por decisión del autor, porque en el muestreo la IA no aportaba nada que una regla aritmética no hiciera mejor —saldo sobre el intervalo o la materialidad, negativos, ceros, códigos repetidos—, y el RAG, que es el énfasis de la tesis, rinde más en el programa de auditoría. **Siguen siendo exactamente dos puntos**: cambió cuál es el segundo, no cuántos son.
>
> - En **4.2**, la asistencia es aritmética y determinista: `GET /fases/{id}/muestreo/revision` (`RevisionAritmeticaPoblacion`). No usa IA ni la columna `candidato_ia`, que queda en el esquema **sin uso**. **[ACTUALIZACIÓN 2026-09-30, V39]** Ahora es `GET /muestreos/{id}/observaciones` (`ObservacionesPoblacion`), con el umbral en la materialidad de desempeño de 4.1 y descarga en `.txt`; sigue sin IA.
> - En **5.1**, la IA recupera de la base de conocimientos los procedimientos que las NIA asocian a cada tipo de riesgo y los propone contra los riesgos ya evaluados en 4.3, con su referencia normativa. Mismo candado que el punto 1. Necesita primero el formulario del programa de auditoría, que todavía no existe.

> **[ACTUALIZACIÓN 2026-09-29] Implementado, con el formulario de 5.1.** Tabla `procedimiento_auditoria` (V33): procedimiento, `riesgo_id` (de la 4.3 del mismo proyecto), `ciclo_id`, `asercion` (las de la NIA 315), `responsable_id` (miembro), `referencia_papel_trabajo`, `referencia_nia`, `sugerido_por_ia`, `justificacion_aceptacion`; los tres vínculos con ON DELETE SET NULL. CRUD en `/fases/{id}/procedimientos` y `/procedimientos/{id}`, con bloqueo optimista. `POST /fases/{id}/procedimientos/sugerencias-ia` no guarda nada; consulta hasta 4 riesgos por vez —primero los sin procedimientos, luego por puntuación— y pide hasta 4 sugerencias (con 6 llegó a 170 s). 409 «Sin riesgos evaluados» con la matriz vacía. El enmascarado es el mismo del punto 1 (`EnmascaradoDelProyecto`) y el registro va a `rag_consulta_log` como `SUGERENCIA_PROCEDIMIENTO` (V33 amplió el CHECK). En el servicio de IA, los riesgos se nombran R1, R2… en el prompt y la aserción se restringe en el propio esquema JSON.

### La regla del candado

> **La IA sugiere, nunca decide.** Toda sugerencia requiere confirmación manual explícita del usuario, que puede modificarla, eliminarla o ignorarla, y siempre puede agregar elementos por su cuenta.

Implicaciones técnicas:
- `sugerido_por_ia` y `candidato_ia` son **banderas de procedencia**, no de aceptación. Un riesgo sugerido por IA que el usuario editó sigue teniendo la bandera en `TRUE` (es trazabilidad pedagógica: el docente debe poder ver qué vino de la IA).
- `poblacion_elemento` tiene dos booleanos distintos e independientes: `candidato_ia` (lo sugirió la IA) y `seleccionado` (el usuario lo confirmó). Nunca los fusiones.
- Cada llamada a la IA se registra en `rag_consulta_log` con el prompt y la respuesta, para auditoría académica.
- **[2026-09-29] La IA lee más del proyecto.** Además del perfil y los cuestionarios, los dos puntos reciben (enmascarado, en `contexto`): la **materialidad** de 4.1 con las cuentas y sus saldos, el **alcance y objetivos** de 2.1, los 5 **hallazgos** más recientes y las **observaciones del revisor** de las sub-fases no aprobadas; 5.1 suma el **muestreo** de 4.2 y, por riesgo, la detección aceptada, la estrategia de control y los comentarios. Lo arma `ContextoDelProyecto`; el servicio de IA pone un tope por sección. La respuesta trae `fuentesConsultadas` para que la pantalla diga qué se leyó. Medido: el prompt ocupa ~1.300–1.400 de los 4.096 tokens.
- **[2026-09-28] Aceptar exige justificar.** Crear un riesgo o un procedimiento con `sugeridoPorIa = true` exige `justificacionAceptacion` (al menos 10 caracteres; 400 si no). Se guarda en `justificacion_aceptacion` (V33, en `riesgo` y `procedimiento_auditoria`) y el docente la ve junto a la marca. Regla única en `shared/ia/JustificacionAceptacion`.

### Contrato HTTP con el servicio Python (propuesto)

```
POST /ia/sugerir-riesgos               (implementado 2026-09-28)
  { proyecto_id, perfil_entidad: {sector_economico, actividad_principal, ...}, cuestionarios: [{nombre, texto}],
    riesgos_existentes: ["..."], maximo: 5, top_k: 5 }            todo ya enmascarado
  → { sugerencias: [ { descripcion, categoria, impacto, probabilidad, referencia_nia, justificacion } ],
      fragmentos: [{documento_id, referencia, distancia}], contexto_recortado, modelo, prompt_usado, respuesta_modelo }
  409 sin fragmentos en la base de conocimientos; 503 sin modelo de lenguaje

POST /ia/extraer-texto                  multipart, parte "archivo" (PDF, .docx o .xlsx) → { texto }

POST /ia/sugerir-procedimientos        (implementado 2026-09-29; reemplaza a /ia/candidatos-muestreo)
  { proyecto_id, riesgos: [ {id, descripcion, categoria, nivel} ], procedimientos_existentes: ["..."],
    maximo: 4, por_riesgo: 2, top_k: 6 }                          todo ya enmascarado
  → { sugerencias: [ { riesgo_id, procedimiento, asercion, referencia_nia, justificacion } ],
      fragmentos, modelo, prompt_usado, respuesta_modelo }         409 sin normas; 503 sin modelo

POST   /ia/documentos/{documento_id}   multipart, parte "archivo" (PDF o Word .docx)
  → { fragmentos }        reemplaza de forma atómica los fragmentos previos de ese documento
DELETE /ia/documentos/{documento_id}
  → { eliminados }        idempotente: 200 con 0 si no había fragmentos
GET    /health
```

> **[ACTUALIZACIÓN 2026-09-28] El servicio existe:** repositorio `sad-ucb-ia` (FastAPI). Hoy implementa la base de conocimientos —`POST`/`DELETE /ia/documentos/{id}` y `/health`—, probada de punta a punta con el botón del diccionario. El **proveedor del modelo de lenguaje es intercambiable** por configuración (`SAD_UCB_IA_LLM_PROVEEDOR`): para la demostración se usa un modelo local con **Ollama** (`llama3.1:8b`), sin cuenta de pago, y pasar a Gemini es agregar un adaptador. Los **embeddings no dependen del proveedor** —se calculan en el servicio con `paraphrase-multilingual-MiniLM-L12-v2`—, así que ese cambio no obliga a reindexar. Para usarlo en local: `SAD_UCB_IA_URL=http://localhost:8000` al levantar el backend. Rendimiento medido y RNF-02: README de `sad-ucb-ia`.

Recomendaciones para el cliente HTTP en Spring: usa `RestClient` (Spring 6+) con timeout explícito (la IA puede tardar), reintentos limitados, y **degradación elegante** — si el servicio de IA está caído, el usuario debe poder seguir trabajando manualmente. La IA es un asistente opcional, nunca un bloqueante del flujo.

> **[ACTUALIZACIÓN 2026-09-11] Base de conocimiento de la IA gestionada desde el diccionario.** En vez de una carga inicial única (el antiguo `POST /ia/indexar-nia`, reemplazado en el contrato de arriba), el SUPERADMIN elige desde el diccionario (Figura 18) qué documentos consulta la IA: `POST /api/v1/diccionario/{id}/ia` los incorpora o reindexa, y `DELETE /api/v1/diccionario/{id}/ia` los retira. Solo se admiten PDF o Word `.docx` (campo `admiteIa` del listado). Así la IA cita lo mismo que el estudiante puede abrir, y la base se actualiza sin programador. Lo que el servicio Python tiene que respetar:
>
> - **Esquema (V17):** `nia_fragmento.documento_id` (NOT NULL, FK a `diccionario_documento` con `ON DELETE CASCADE`) y, en `diccionario_documento`, `estado_ia` (`NULL`/`INDEXANDO`/`INDEXADO`/`ERROR`) y `fragmentos_ia`. El estado lo lleva Spring y los fragmentos solo Python. Única excepción a "un solo escritor": el cascade borra los fragmentos al eliminar el documento, aunque el servicio de IA esté caído.
> - **Reemplazo atómico:** reindexar un documento borra sus fragmentos e inserta los nuevos en una sola transacción. Si falla, quedan los anteriores, y Spring conserva `fragmentos_ia`.
> - **Síncrono:** Spring espera la respuesta dentro de la misma petición (`sad-ucb.ia.timeout-respuesta`, 5 min por defecto). En Cloud Run, con CPU solo durante las peticiones, el trabajo en segundo plano después de responder se queda sin CPU; por eso no hay colas. El timeout de petición de Cloud Run tiene que ser mayor que ese tope, tanto en el backend como en el servicio de IA.
> - **Errores:** 400/413/415/422 con `{"detail": "..."}` (el formato de FastAPI) describen un problema del documento, y ese `detail` le llega al usuario como 400 "Documento no procesable". Cualquier otra respuesta, un timeout o la falta de conexión se traducen a 503 "Servicio de IA no disponible".
> - **Modelo de embeddings:** `vector(384)` fija la dimensión. Las NIA están en español, así que conviene un modelo multilingüe de 384 dimensiones (`paraphrase-multilingual-MiniLM-L12-v2`) en lugar de `all-MiniLM-L6-v2`, entrenado casi solo en inglés.
> - **Configuración:** `SAD_UCB_IA_URL` (vacía = IA deshabilitada: `IaNoConfiguradaClient` responde 503) y `SAD_UCB_IA_TIMEOUT_RESPUESTA`. El cliente vive en `shared/ia/` (`IaClient`, `HttpIaClient`) y es el mismo que usarán los dos puntos del candado.

---

## 8. Base de datos — 28 tablas

El script SQL definitivo está en el repositorio (`sad_ucb_postgresql.sql`). Fue **validado ejecutándolo contra un PostgreSQL real**: las 28 tablas se crean sin errores, y se probó funcionalmente el modelo de estados y la columna generada.

### Archivos entregados

| Archivo | Uso |
|---|---|
| `sad_ucb_postgresql.sql` | **El bueno.** Para Cloud SQL y para la migración Flyway `V1__baseline.sql` |
| `sad_ucb_vertabelo.sql` | Solo para documentación en Vertabelo (usa `IDENTITY` y `puntuacion` sin expresión generada) |
| `sad_ucb_diagrama_er.mermaid` | Diagrama ER para el documento de tesis |
| `sad_ucb_cambios.md` | Changelog del diseño (24 → 28 tablas) |

> ⚠️ **Usa `sad_ucb_postgresql.sql` verbatim como baseline de Flyway.** No lo regeneres desde las entidades JPA con `ddl-auto: update`. El esquema es la fuente de verdad; las entidades se escriben para calzar con él, no al revés. Configura `spring.jpa.hibernate.ddl-auto: validate`.

### Las 28 tablas por módulo

**Módulo 1 — Seguridad:** `usuario`, `token_revocado`
**Módulo 2 — Proyectos y RBAC:** `proyecto`, `proyecto_miembro`
**Módulo 3 — Fases:** `fase`, `fase_historial`
**Módulo 4 — Contenido de fases:** `evidencia`, `entorno_externo`, `entorno_externo_competidor`, `naturaleza_entidad`, `alcance_objetivo`, `equipo_encargo`, `tiempo_recurso`, `tiempo_recurso_sucursal`, `tiempo_recurso_entregable`
**Módulo 5 — Riesgos:** `materialidad`, `riesgo`
**Módulo 6 — Muestreo:** `muestreo`, `poblacion_elemento`, `muestreo_elemento`
**Módulo 7 — Hallazgos:** `hallazgo`
**Módulo 8 — MPA:** `mpa`
**Módulo 9 — Diccionario:** `diccionario_documento`
**Módulo 10 — Trazabilidad:** `auditoria_log`
**Módulo 11 — Notificaciones:** `notificacion`
**Módulo 12 — RAG:** `nia_fragmento`, `rag_consulta_log`
**Módulo 13 — Evaluación académica:** `evaluacion`

### Decisiones de diseño CERRADAS (no re-litigar)

1. **`BIGSERIAL` para todas las PKs.** No UUID.
2. **`TIMESTAMPTZ` para todas las fechas con hora.** `DATE` para fechas sin hora.
3. **Borrado lógico solo en `usuario`** (campo `activo`). El resto usa borrado físico con `ON DELETE CASCADE` donde corresponde.
4. **Tablas append-only para trazabilidad:** `fase_historial`, `auditoria_log`, `rag_consulta_log`. Nunca `UPDATE` ni `DELETE` sobre ellas.
5. **pgvector en la misma BD**, no ChromaDB separado (menos infraestructura, menos costo).
6. **`evidencia` es la tabla centralizada de TODOS los archivos**, con un campo `contexto` que clasifica el tipo. No crear tablas de archivos por módulo.
7bis. **Modelo de riesgo de auditoría (2026-09-17).** `riesgo` guarda `riesgo_control` y `riesgo_deteccion` (`ALTO`/`MODERADO`/`BAJO`, nullables). El **riesgo inherente** es la banda de `puntuacion` —así lo valora la NIA 315, por verosimilitud y magnitud— y el de **incorrección material** es inherente × control: los dos se derivan en `ModeloRiesgoAuditoria`, no se guardan. El de detección se guarda porque el sistema lo sugiere (inverso del de incorrección material) pero lo decide el auditor. **Los cortes de las bandas (5 y 12) están duplicados en el frontend** (`src/lib/riesgo.ts`): dejaron de ser decisión de color al entrar en el documento del MPA, y los mismos nueve pares de la matriz están testeados en los dos repos.

7. **`riesgo.puntuacion` es columna generada** (`impacto * probabilidad`) en PostgreSQL. No la escribas desde Java; Hibernate debe marcarla `@Generated` / `insertable=false, updatable=false`.
8. **`equipo_encargo` y `proyecto_miembro` son tablas distintas a propósito.** La primera es un roster descriptivo de texto libre (Nombre/Cargo/Responsabilidad) de la pantalla "Alcance y objetivos"; la segunda es el RBAC real con permisos. **No las fusiones.**

### El campo `evidencia.contexto`

Valores válidos (CHECK constraint en la BD):

`cuestionario_ci`, `flujograma`, `analisis_riesgo`, `estados_financieros`, `poblacion_muestreo`, `mpa_borrador`, `mpa_final`, `programa_auditoria`, `otro`

Este campo es el que hace que varios requisitos se resuelvan **sin tablas nuevas**. Ejemplos:
- "Subir programas de auditoría al final" → `contexto = 'programa_auditoria'`, `fase_id` = fase `'5'`
- ~~"Naturaleza de la entidad debe permitir subir análisis de riesgo" → `contexto = 'analisis_riesgo'`, `fase_id` = fase `'1.2'`~~ — **[ACTUALIZACIÓN 2026-09-22]** en 1.2 ahora va como `'otro'` (documentos de respaldo), ver §9 fila 3. `'analisis_riesgo'` queda para 4.3
- "Cuestionarios de control interno" → `contexto = 'cuestionario_ci'`, `fase_id` = fase `'3.1'`

Si aparece un nuevo tipo de documento, el cambio es agregar un valor al CHECK, no crear una tabla.

---

## 9. Cambios ya aplicados al diseño (contexto histórico)

Estos cinco cambios fueron pedidos por el director de Contaduría tras la presentación de mockups y **ya están incorporados** en el SQL entregado:

| # | Pedido | Solución aplicada |
|---|---|---|
| 1 | Subir programas de auditoría además del MPA | Valor `'programa_auditoria'` en `evidencia.contexto` |
| 2 | Estados de fase = preparado / aprobado / observado | Enum nullable de 3 valores (`NULL` = por iniciar) |
| 3 | Naturaleza de la entidad debe permitir subir análisis de riesgo | Valor `'analisis_riesgo'` en `evidencia.contexto`. **[ACTUALIZACIÓN 2026-09-22]** Se sigue pudiendo subir, pero ya no con un bloque propio: tener dos zonas de subida en 1.2, una con el mismo nombre que la de 4.3, confundía. Va a los documentos de respaldo genéricos (`'otro'`) con una **descripción opcional** que dice qué es (columna `evidencia.descripcion`, V24, disponible para cualquier archivo). La V24 pasó a `'otro'` los archivos de 1.2 que ya existían, lo que además los sacó del anexo "Mapa de calor de riesgos" del MPA, donde se colaban sin corresponder |
| 4 | Alcance y objetivos: un solo texto "alcance del trabajo" | Columna `alcance_objetivo.alcance_trabajo` (reemplaza lista múltiple) |
| 5 | Evaluación de riesgos para generar mapa de calor | Se calcula de `riesgo.impacto` × `riesgo.probabilidad` (sin tabla nueva) |

### Cambio estructural anterior, también ya aplicado

**Los cuestionarios de control interno ya NO son formularios interactivos.** Fueron reemplazados por simple subida de archivos: el estudiante completa los cuestionarios fuera del sistema y sube el documento como evidencia.

Consecuencia: las pantallas "Cuestionarios de control interno" y "Gestión de preguntas CI" que aparecen en el documento de mockups (secciones 4.4.2.16 y 4.4.2.18) están **OBSOLETAS y deben ignorarse**. No existe tabla de preguntas, ni de respuestas, ni de ciclos. Las fases 3.1 y 3.2 se resuelven únicamente con `fase` + `evidencia`.

**Si ves esas pantallas en el PDF de mockups, no las implementes.**

### Funcionalidad descartada

El botón "Revisión IA" que aparece en el mockup de la pantalla de MPA fue **descartado**. No se diseñó tabla ni lógica para él y no debe implementarse.

---

## 10. Inventario de pantallas → endpoints REST

Derivado de los 32 mockups aprobados. Prefijo sugerido: `/api/v1`.

### Autenticación y perfil
| Método | Endpoint | Pantalla origen |
|---|---|---|
| POST | `/auth/register` | Registro de usuarios |
| POST | `/auth/login` | Inicio de sesión |
| POST | `/auth/logout` | (revoca el par completo → `token_revocado`; ver nota del 2026-09-21) |
| POST | `/auth/refresh` | — |
| POST | `/auth/cambiar-password` | **[2026-09-07]** Cambio de la propia contraseña — ver nota abajo |
| POST | `/auth/google`, `/auth/google/registro` | **[2026-09-30, V40]** Continuar con Google — ver nota abajo |
| POST | `/auth/definir-password` | **[2026-09-30, V40]** Contraseña para una cuenta creada con Google |
| GET | `/auth/me` | Perfil (navbar) |

**[ACTUALIZACIÓN — 2026-09-30, V40] Continuar con Google (OpenID Connect).** El navegador obtiene un ID token con Google
Identity Services y el backend lo verifica (`VerificadorGoogle`, con `spring-security-oauth2-jose`: firma contra el JWKS
de Google, emisor, **audiencia = Client ID**, vencimiento, `email_verified`) y emite el mismo par de tokens propio que
`/auth/login`. No es un cliente OAuth2 ni un servidor de recursos: Google solo dice quién es la persona, y el *client
secret* no se usa. La cuenta se reconoce por `usuario.google_sub`; una cuenta existente con ese correo se vincula sola
solo si Google es dueño del correo (Gmail o Workspace, claim `hd`) — si no, 409. Sin cuenta: **404 «Cuenta no
registrada»** con `email`/`nombre`, y el frontend pregunta antes de crearla (`/auth/google/registro`), por el riesgo de
entrar con la cuenta de Google equivocada y no recibir las invitaciones. `password_hash` pasó a ser opcional, con un
`CHECK` que exige contraseña o Google. Las cuentas sin contraseña la definen con `/auth/definir-password` confirmando con
Google en el momento (token de la misma cuenta, de menos de 10 minutos). **Sin límite de dominio por decisión del autor
(se quiere ofrecer fuera de la UCB)**; configurable con `SAD_UCB_GOOGLE_DOMINIOS_PERMITIDOS`. Sin
`SAD_UCB_GOOGLE_CLIENT_ID`, 503. Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN — 2026-09-21] `POST /auth/logout` revoca el par completo.** Hasta acá revocaba **solo el access token**, y el refresh token seguía canjeable en `/auth/refresh` durante sus siete días de vida. Dicho sin rodeos: **cerrar sesión no cerraba la sesión** — bastaba un refresh para volver a entrar. Verificado con `curl` el 2026-09-16 (logout 204, `/me` 401, `/refresh` **200**) y anotado como la única deuda 🔴.

- **El problema de fondo era que el backend no podía llegar de un token al otro:** los dos `jti` son UUID independientes, ningún claim los enlazaba y no se persistía la relación. Se resolvió grabando dentro del access token cuál es su refresh: claims `rjti` (el jti) y `rexp` (su vencimiento), y `emitirPar` genera ahora el refresh **primero** para poder enlazarlo.
- **No hubo cambio de contrato.** La alternativa obvia —que el cliente mandara el refresh token en el cuerpo del logout— se descartó: deja la garantía en manos del cliente, y el frontend ya se traga los errores de logout (`.catch(() => undefined)`), así que un fallo ahí sería invisible. Con los claims la sostiene el servidor.
- **`rexp` viaja como claim en vez de calcularse** al revocar (`iat` + los días configurados) porque la configuración puede cambiar: bajarla de 7 a 3 días le pondría a un token viejo una fecha anterior a la real, y una futura purga de `token_revocado` borraría su fila mientras el token todavía vale, **devolviéndole validez a algo revocado**. Esa purga dejó de ser futura el mismo día: `PurgaTokensRevocados` (`@Scheduled`, cron diario de madrugada) borra las filas ya vencidas, y usa exactamente `expiraEn` — no `iat` más los días configurados — para no caer en el error que este párrafo describe.
- **Cierra solo este dispositivo.** No incrementa `tokenGeneracion` a propósito: eso cerraría las sesiones de todos los dispositivos de esa persona, que no es lo que nadie espera de un botón "cerrar sesión". Para eso está cambiar la contraseña. Hay un test que lo fija (`logoutNoAfectaLaSesionDeOtroDispositivo`).
- **Dos casos borde:** los access tokens emitidos antes del cambio no llevan `rjti`, así que su logout revoca solo el access, como antes (ventana de 30 minutos); y si alguien rotó el refresh y después cierra sesión con el access viejo, ese `rjti` ya está revocado — se comprueba antes de insertar, porque `token_jti` es `UNIQUE` y la violación sería un 500 justo al cerrar sesión.
- **Por qué sobrevivió tanto:** `logoutRevocaElAccessToken` pasaba, y comprobaba exactamente la mitad que sí funcionaba. Un test verde solo cubre lo que mira.

> **[PARCIALMENTE SUPERADA — 2026-09-20]** La nota que sigue dice que un administrador *"no puede resetear la de otro por acá — para eso no hay endpoint todavía"*. Lo primero sigue siendo cierto (este endpoint opera solo sobre la cuenta del propio token); lo segundo ya no: existe `POST /usuarios/{id}/resetear-password`, ver la nota del 2026-09-20 más abajo. Y `cambiar-password` ganó dos responsabilidades nuevas: apaga la marca `password_temporal` y registra `USUARIO_PASSWORD_DEFINIDA`.

**[ACTUALIZACIÓN — 2026-09-07] `POST /auth/cambiar-password`.** Hasta ahora nadie podía cambiar su contraseña — el SUPERADMIN elige la del alumno al crear la cuenta y queda vigente para siempre, lo que debilita la autoría que `fase.preparado_por`/`revisado_por` intentan registrar. El endpoint opera **solo sobre la cuenta del propio token** (`id` nunca viene por parámetro; un SUPERADMIN no puede resetear la de otro por acá — para eso no hay endpoint todavía, ver `HANDOFF.md` §14 si hace falta abrirlo más adelante). Body `{passwordActual, passwordNueva}`; `passwordNueva` pasa por `@PasswordSegura` (misma regla del registro). 401 si `passwordActual` no coincide (`ContrasenaActualIncorrectaException`, distinguible del 400 de formato), 400 si la nueva es igual a la actual (`ContrasenaSinCambiosException`), 204 si todo sale bien.

**Decisión explícita: invalida todas las sesiones abiertas del usuario, en cualquier dispositivo.** Cada `Usuario` tiene un contador `tokenGeneracion` (empieza en 0); cada access/refresh token lleva grabado ese valor al emitirse (claim `"gen"`, `JwtService`), y tanto `JwtAuthenticationFilter` como `AuthService.refrescar` rechazan cualquier token cuyo `gen` no coincida exactamente con el actual. Cambiar la contraseña incrementa el contador, así que el access token viejo deja de servir de inmediato (no hay que esperar a que expire) y el refresh token viejo tampoco puede usarse para renovar. **Esto es intencional, no un efecto secundario**: es justo el motivo por el que alguien cambia su contraseña con urgencia (sospecha que se la robaron), y el frontend necesita saberlo para avisar "vas a tener que volver a iniciar sesión en tus otros dispositivos" en la UI. Se prefirió un contador entero a comparar contra una marca de tiempo (`tokensValidosDesde`, primer intento, migración `V12`, luego revertido en `V13`) porque el claim `"iat"` de un JWT es un `NumericDate` en **segundos** (RFC 7519, sin fracción) — comparar contra un timestamp con precisión de microsegundos dejaba una ventana de un segundo en la que un token emitido junto con el cambio de contraseña podía seguir pareciendo válido o inválido de forma ambigua (se detectó porque rompía casi toda la suite de tests, que crea usuario+login en el mismo instante). El contador no tiene esa ambigüedad: es una comparación de igualdad exacta, sin ninguna dependencia del reloj.

### Gestión de usuarios (solo ADMINISTRADOR)
| Método | Endpoint |
|---|---|
| GET | `/usuarios` (paginado: ID, nombre, email, estado, rol) |
| POST | `/usuarios` |
| PUT | `/usuarios/{id}` (409 si quien llama se desactiva o se degrada a sí mismo — ver nota `[ACTUALIZACIÓN — 2026-09-07 (2)]` y su corrección del 2026-09-20) |
| DELETE | `/usuarios/{id}` (borrado lógico → `activo = false`; 409 si quien llama se desactiva a sí mismo) |
| POST | `/usuarios/{id}/resetear-password` (**[2026-09-20]** genera una contraseña temporal y la devuelve en claro, una sola vez — ver nota abajo) |

Las cinco dejan rastro en la bitácora cuando cambian algo (`USUARIO_CREADO`, `USUARIO_ROL_CAMBIADO`, `USUARIO_DESACTIVADO`, `USUARIO_REACTIVADO`, `USUARIO_PASSWORD_RESETEADO`), y avisan a los demás administradores si la cuenta afectada es de administración — ver §5.

**[ACTUALIZACIÓN — 2026-09-20] `POST /usuarios/{id}/resetear-password` y la marca de contraseña temporal.** El sistema no manda correos (punto abierto 8 de §14), así que no hay ni puede haber un "olvidé mi contraseña", y hasta acá **una contraseña perdida era una cuenta perdida**: la única salida era crear otra cuenta, con lo que la persona perdía su historial y las fases seguían apuntando al usuario viejo. Ahora un ADMINISTRADOR genera una contraseña al azar y se la entrega a mano.

- **Devuelve el secreto en claro, una sola vez** (`PasswordTemporalResponse`, el único DTO del proyecto que hace eso). No se guarda en claro en ningún lado: de la base sale el hash. Si se pierde antes de entregarla, la salida es generar otra — la anterior deja de servir.
- **La contraseña generada está pensada para dictarse**, no para recordarse (`GeneradorPasswordTemporal`): tres grupos de cuatro separados por guiones, alfabeto sin los caracteres que se confunden al dictar (`l`, `o`, `i`, `0`, `1`). Cumple `@PasswordSegura` **por construcción** —coloca a propósito una letra y un dígito y después baraja—, no por reintentos. ~59 bits de entropía.
- **Cuatro efectos:** incrementa `token_generacion` (cierra las sesiones abiertas del afectado, mismo mecanismo que el cambio de contraseña propio), marca `usuario.password_temporal`, registra `USUARIO_PASSWORD_RESETEADO` —**sin la contraseña**, la lista blanca de `UsuarioService.detalle` es lo que lo garantiza— y notifica **al propio afectado**, que es el único caso del módulo en que se le avisa a la persona sobre la que se actúa: es quien puede darse cuenta de que nunca pidió ese restablecimiento. Si el afectado es ADMINISTRADOR, además se avisa a los demás.

  > **Ojo con la redacción de ese aviso, que es contraintuitiva.** El mensaje **no** puede pedirle a la persona que defina una contraseña, aunque sea exactamente lo que tiene que hacer: es **imposible de leer antes de haberlo hecho**. Con la marca puesta, `GET /notificaciones` cae en el 403 del filtro, y la única pantalla a la que el frontend la deja llegar no tiene campana. Para cuando alguien abre su bandeja, ya definió la suya, y una instrucción en futuro sonaría a que quedó algo pendiente. Por eso el texto es un **hecho más una salida** ("*X restableció tu contraseña. Si no lo pediste, avisa a un administrador*"), que es para lo que el aviso existe: ser el hilo del que tirar ante un restablecimiento que nadie pidió. Hay un test que lo fija.

- **409 sobre la cuenta propia** (`AutoBloqueoAdministradorException`): la acción mataría la sesión de quien la pide en el mismo request que le devuelve la contraseña. Para eso está `/auth/cambiar-password`, que reautentica.
- **Mientras la marca esté puesta, `PasswordTemporalFilter` responde 403 a toda la API** salvo `GET /auth/me`, `POST /auth/cambiar-password` y `POST /auth/logout`. Sin ese filtro, "el usuario está obligado a definir una contraseña propia" sería una promesa del frontend que se saltea llamando la API directo — y con ella se cae el motivo entero de que la contraseña sea temporal, que es que el administrador deje de conocer una credencial usable de otra persona (NIST SP 800-63B lo pide para todo secreto generado por el sistema y entregado por un tercero). El rol no le gana al candado: un ADMINISTRADOR con contraseña temporal tampoco administra.
- **El 403 lleva `title: "Contraseña temporal"`, distinto del genérico de `accessDeniedHandler`.** No es cosmético: el frontend trata cualquier 403 como sesión rechazada y cierra la sesión, así que con el title genérico el candado **expulsaría** al usuario en vez de encerrarlo.
- El filtro va **después** de `JwtAuthenticationFilter` (lee el flag del `CustomUserDetails` ya cargado, sin un `findById` extra por request) y por lo tanto después del de CORS, que es lo que hace que su 403 salga con `Access-Control-Allow-Origin`. Sin eso el navegador reporta un error de CORS y nunca muestra el motivo — **con `curl` no se detecta**.
- **Limitación asumida:** `Usuario` no tiene `@Version`, así que dos administradores restableciendo a la misma persona a la vez dejan valer al último, y el primero se queda con un papel inservible.
- `AdminBootstrapRunner` fuerza `password_temporal = false` al rescatar una cuenta: si no, rescatar una que había sido restablecida la dejaría chocando contra el candado, justo cuando ya no queda nadie que pueda destrabarlo.

### Bitácora (solo ADMINISTRADOR)
| Método | Endpoint |
|---|---|
| GET | `/auditoria` (paginado, más reciente primero; filtros opcionales `q` —nombre o correo del autor—, `soloAdministradores`, `accion`, `usuarioId`, `proyectoId`, `desde`, `hasta`) |
| GET | `/auditoria/acciones` (los valores de `accion` que hoy existen en la tabla) |

No hay POST, PUT ni DELETE: es solo lectura a propósito.

**[ACTUALIZACIÓN — 2026-09-04]** Política de contraseña real en el backend (antes solo existía del lado del frontend, cualquiera que llamara la API directo podía registrarse con `12345678`): `@PasswordSegura` (`modules/seguridad/validation/`), aplicada en `RegisterRequest.password` y `UsuarioCreateRequest.password` — los dos únicos puntos donde se fija una contraseña nueva. Regla: **8 a 72 caracteres, al menos una letra y al menos un número**. Sin mayúsculas ni símbolos obligatorios a propósito (NIST 800-63B, prioriza largo sobre reglas de composición rígidas). El máximo es 72, no 100 como decía el `@Size` original — es el límite real de `BCryptPasswordEncoder` (bcrypt rechaza con `IllegalArgumentException` cualquier contraseña de más de 72 bytes); se descubrió al testear el borde superior de la regla nueva, un caso que ningún test anterior había ejercitado. `LoginRequest` **no** valida esta regla a propósito — solo compara contra el hash guardado, para no dejar afuera cuentas creadas antes de esta regla.

**[ACTUALIZACIÓN — 2026-09-07]** El máximo de la nota anterior no era realmente 72 *caracteres* — `PasswordSeguraValidator` contaba `password.length()` (caracteres UTF-16), pero el límite de bcrypt es 72 *bytes* UTF-8. Una contraseña con tildes puede tener menos caracteres que bytes (71 "á" + 1 dígito = 72 caracteres pero 143 bytes, porque cada "á" ocupa 2 bytes en UTF-8) — pasaba la validación y reventaba después en el encoder con un 500 crudo (`IllegalArgumentException`), exactamente el caso que la anotación existe para evitar. Corregido comparando `password.getBytes(StandardCharsets.UTF_8).length` contra el máximo; el mínimo de 8 sigue siendo en caracteres.

> **[SUPERADA — 2026-09-20]** La nota que sigue afirma que el sistema opera con un **único** administrador. **Ya no es así**, y era una premisa discutible incluso entonces: un administrador único es un punto de falla, y el rescate de `AdminBootstrapRunner` exige reiniciar el servidor. Hoy puede haber varios, cualquiera puede suspender o degradar a otro, y lo que sostiene la seguridad no es la unicidad sino el registro y el aviso (ver §5). **Lo que sigue valiendo de la nota**: el guard de auto-bloqueo sobre la propia cuenta, la verificación de "queda al menos uno activo", y el porqué de `existsByRolSistemaAndActivoTrue`. Léela con `SUPERADMIN` = `ADMINISTRADOR`.

**[ACTUALIZACIÓN — 2026-09-07 (2)] El sistema opera con un único SUPERADMIN — invariante de dominio, no un detalle de implementación.** No hay noción de "SUPERADMIN de respaldo" ni proceso de recuperación entre pares: si la única cuenta con `rolSistema=SUPERADMIN` y `activo=true` queda inutilizable, nadie puede volver a administrar el sistema sin editar la base a mano. Dos mecanismos sostienen esta invariante, en capas distintas:

- **Guard de auto-bloqueo** (`AutoBloqueoSuperadminException`, 409, mismo patrón que `UltimoMiembroException`/`BalanceMinimoRolException` a nivel proyecto): un SUPERADMIN no puede, sobre su **propia** cuenta, (a) `DELETE /usuarios/{id}` (desactivarse), (b) `PUT /usuarios/{id}` con `activo:false`, ni (c) `PUT /usuarios/{id}` con `rolSistema` distinto de `SUPERADMIN` (degradarse — mismo efecto práctico que desactivarse). Sobre **cualquier otra** cuenta (incluido otro SUPERADMIN) estas tres operaciones siguen funcionando normal — el guard es específicamente sobre uno mismo. `UsuarioService` recibe el id del solicitante desde el controller (`@AuthenticationPrincipal`, mismo mecanismo que `EvidenciaController`), no lo lee del `SecurityContext` internamente. Hay además una verificación extra de "queda al menos un SUPERADMIN activo" al final de `eliminar`/`actualizar` — **defensa en profundidad, no la regla que sostiene la invariante**: los tres chequeos de arriba ya la garantizan matemáticamente (quien ejecuta la acción está activo por definición y no puede tocarse a sí mismo), esta es una red para código futuro que toque usuarios sin pasar por estos dos métodos (un borrado físico, una importación masiva).
- **`UsuarioRepository.existsByRolSistemaAndActivoTrue`**, no `existsByRolSistema` (que no mira `activo`) — es la que puede detectar que el sistema quedó sin SUPERADMIN *operable* (uno desactivado por un dump restaurado o una edición manual de la base sigue "existiendo" para `existsByRolSistema`, pero no puede loguearse). La usan tanto el guard de arriba como `AdminBootstrapRunner` (ver nota siguiente).

**[ACTUALIZACIÓN — 2026-09-07 (3)] `AdminBootstrapRunner` — de sembrado de dev a mecanismo de rescate ("break-glass").** Antes era `@Profile("dev")` con las credenciales de conveniencia hardcodeadas solo en `application-dev.yaml` — en producción no había forma de crear el primer SUPERADMIN, y como el sistema opera con uno solo (nota anterior), tampoco había forma de recuperarlo si esa cuenta quedaba inutilizable. Ahora:

- Sin `@Profile`: corre en cualquier entorno. Actúa solo si hay configuración de rescate presente (`BOOTSTRAP_ADMIN_EMAIL`/`BOOTSTRAP_ADMIN_PASSWORD` no vacíos) — `application.yaml` (base) las deja vacías a propósito (`${BOOTSTRAP_ADMIN_EMAIL:}`); los defaults de conveniencia (`admin@ucb.edu.bo`/`admin123`) siguen solo en `application-dev.yaml`.
- El disparo pasó de "existe algún SUPERADMIN" a "existe algún SUPERADMIN **activo**" (`existsByRolSistemaAndActivoTrue`) — eso es lo que lo convierte en rescate: con la config presente pero un SUPERADMIN ya operable, no hace nada (no es un reset de contraseña en cada arranque); sin ninguno operable, entra a rescatar.
- **Nunca inserta a ciegas** — `usuario.email` es `UNIQUE`, así que si la cuenta ya existe (desactivada o degradada a `USUARIO`) busca por email primero y **reactiva** (fuerza `activo=true`, `rolSistema=SUPERADMIN`, re-hashea la contraseña configurada) en vez de intentar un `save` de una fila nueva, que reventaría el arranque con una violación de constraint.
- **Falla rápido y ruidoso**: sin SUPERADMIN activo y sin configuración de rescate, `run()` tira `IllegalStateException` con el nombre de las variables que faltan — Spring Boot aborta el arranque completo. Un despliegue que no levanta es preferible a uno que levanta y nadie puede administrar.
- Cada reactivación o creación queda en `WARN` con el email — tiene que ser visible en los logs de Cloud Run, es literalmente romper el vidrio de emergencia.
- Procedimiento operativo (tres pasos) documentado en `NEXT_STEPS.md`, para no repetirlo acá.

**[ACTUALIZACIÓN — 2026-09-04 (2)]** `GET /usuarios` gana dos filtros opcionales, a pedido del frontend (Figura 27, ~40 cuentas ya incómodas de recorrer a mano): `q` (texto libre, parcial, sin distinguir mayúsculas, contra `nombre` **o** `email`) y `activo` (Boolean). Ambos opcionales y combinables (AND); ausentes o vacíos, el endpoint se comporta igual que antes. El filtro va en la consulta (`UsuarioRepository.buscar`, `Page<Usuario>`), no en memoria después de paginar — así `totalElements`/`totalPages` reflejan el total filtrado real. Decisión explícita sobre acentos: **no se resuelven** — "Perez" no encuentra a "Pérez". Se descartó habilitar la extensión `unaccent` de Postgres (exigiría una migración Flyway + índice funcional) por ser desproporcionado para ~40 registros de una pantalla administrativa interna; ver el motivo completo en `NEXT_STEPS.md`. Nota técnica: el patrón `%texto%` se arma en Java (`UsuarioService.listar`) antes de bindearlo, no con `CONCAT()`/`LOWER()` sobre el parámetro en la consulta JPQL — esa combinación dispara `function lower(bytea) does not exist` en Postgres cuando el parámetro es `null` (Hibernate no logra inferir su tipo dentro de la función). Mismo cuidado aplica a cualquier filtro de texto opcional futuro que use `LIKE`.

### Dashboard
| Método | Endpoint | Devuelve |
|---|---|---|
| GET | `/dashboard` | Proyectos recientes + contadores por estado + notificaciones no leídas |

Un solo endpoint agregado para no hacer 3 llamadas desde el frontend.

### Proyectos

**Período académico [ACTUALIZACIÓN — 2026-09-04 (4)] — concepto de dominio, no detalle de implementación.** Cada semestre entra una cohorte nueva de estudiantes y crea sus propios proyectos; con el tiempo, la lista acumulada de proyectos crece indefinidamente y "mostrar lo de este semestre" deja de ser algo que `q`/`estado` puedan resolver por sí solos. Se agregó `proyecto.periodo` (`VARCHAR(10)`, formato fijo `AAAA-N` con `N ∈ {1,2}`, ej. `"2026-1"`) para poder agrupar por cohorte.

Decisiones de diseño, explícitas:
- **No se deriva de `fechaInicio`.** Un proyecto puede empezar en enero y cruzar el corte del semestre académico (que no coincide con la mitad exacta del calendario), y un valor calculado no se puede corregir a mano cuando queda mal. `periodo` es un campo propio, explícito y editable.
- **No se resolvió borrando lo viejo.** Los proyectos son trabajos calificados; el historial de fases (`fase_historial`) es la evidencia de lo que hizo cada estudiante. `periodo` es para *filtrar* el acumulado, no para purgarlo.
- **Formato fijo, no texto libre**, porque todo el valor de la columna es agrupar: con texto libre conviven `"2026-1"`, `"2026-I"`, `"1/2026"` y `"Semestre 1"` como si fueran cohortes distintas, y el filtro deja de servir. El formato `AAAA-N` además ordena bien alfabéticamente (`"2026-1" < "2026-2" < "2027-1"`), sin lógica de ordenamiento especial en el backend.
- **Nullable en la base, obligatorio al crear.** Los proyectos anteriores a este concepto no pertenecen a ninguna cohorte real — inventarles una sería peor que dejarlos sin dato. `ProyectoCreateRequest.periodo` es `@NotBlank @Pattern`, así que todo proyecto nuevo de acá en adelante lo tiene. Editable en `ProyectoUpdateRequest` (opcional ahí, para no bloquear la edición de un proyecto legado sin periodo) para corregir uno creado en la cohorte equivocada.

| Método | Endpoint |
|---|---|
| GET | `/proyectos?q=&estado=&periodo=` (lista: ID, nombre, razón social, estado, periodo; los tres filtros opcionales y combinables por AND, ver nota `[ACTUALIZACIÓN — 2026-09-04 (3)]` sobre `q`/`estado`) |
| GET | `/proyectos/periodos` (valores de `periodo` distintos entre los proyectos visibles para el usuario — mismo autoscoping que el listado —, descendente, sin nulos; para poblar el desplegable de filtro) |
| GET | `/proyectos/{id}` |
| POST | `/proyectos` (datos generales + miembros; **crea las 10 fases**) |
| PUT | `/proyectos/{id}` |
| DELETE | `/proyectos/{id}` (borrado físico, solo revisor — ver nota `[ACTUALIZACIÓN — 2026-09-07]` sobre las FK y el guard de fases aprobadas) |
| GET | `/proyectos/{id}/fases` (índice con progreso % y estado por fase padre) |
| GET/POST/PUT/DELETE | `/proyectos/{id}/miembros` — **[ACTUALIZACIÓN — 2026-09-08]** `PUT .../miembros/{usuarioId}` exige revisor y prohíbe auto-cambio, ver nota abajo |

**[ACTUALIZACIÓN — 2026-09-07]** `DELETE /proyectos/{id}` fallaba con 500 (`DataIntegrityViolationException`, traza expuesta) en cualquier proyecto con algo de actividad — bastaba con que alguien preparara una sola fase (genera `notificacion`) para volverlo imborrable. Causa: `notificacion.proyecto_id`/`fase_id`, `auditoria_log.proyecto_id` y `rag_consulta_log.proyecto_id` no tenían `ON DELETE` en el baseline (a diferencia de `proyecto_miembro`, `fase` y `evidencia`, que sí cascadeaban desde el principio). Migración `V11__proyecto_delete_fk.sql`, con criterio distinto por tabla, no cascade parejo: `notificacion` → `ON DELETE CASCADE` (una notificación sobre un proyecto que ya no existe no le sirve a nadie); `auditoria_log`/`rag_consulta_log` → `ON DELETE SET NULL` (son trazabilidad — la entrada tiene que sobrevivir al borrado del proyecto, o se pierde el rastro justo de la acción más destructiva del sistema; ambas columnas ya eran nullable).

Además, decisión de negocio: un proyecto con al menos una fase `APROBADO` **no se puede borrar** (409, `ProyectoConFasesAprobadasException`) — es trabajo terminado y calificado de un estudiante. El borrado físico queda para proyectos creados por error o de prueba, donde ninguna fase llegó a aprobarse. `ProyectoService.eliminar` ahora lleva `@Auditable(accion = "PROYECTO_ELIMINADO")` (antes no tenía ninguna auditoría) — el registro queda con `proyecto_id = NULL` desde el insert (el proyecto ya no existe para cuando el aspecto corre, no hay id al que apuntar), pero el id borrado se preserva en el `detalle` JSON del log.

**[ACTUALIZACIÓN — 2026-09-03]** `POST /proyectos/{id}/miembros` (agregado directo por `usuarioId`) sigue existiendo, pero la forma recomendada de sumar gente a un proyecto ya en marcha es por **invitación**, no agregado directo — porque `GET /usuarios` (la única forma de resolver un `usuarioId`) es SUPERADMIN-only, y un miembro normal no tenía cómo buscar a un colega. Módulo nuevo `invitacion`:

| Método | Endpoint | Quién |
|---|---|---|
| POST | `/proyectos/{id}/invitaciones` (body: `email`, `rol`) | cualquier miembro del proyecto |
| GET | `/proyectos/{id}/invitaciones` (todas, cualquier estado) | cualquier miembro del proyecto |
| GET | `/invitaciones` (propias, solo `PENDIENTE`) | autoscoped al token |
| POST | `/invitaciones/{id}/aceptar` / `.../rechazar` | solo el invitado |
| DELETE | `/invitaciones/{id}` (cancelar, **[ACTUALIZACIÓN — 2026-09-08]**) | cualquier miembro del proyecto de la invitación |

El email se resuelve contra `usuario.email` — si no existe cuenta, 404 (no se manda invitación a alguien sin cuenta, el registro sigue cerrado). Si el invitado ya es miembro, 409 (`MiembroYaExisteException`, reutilizada). Solo puede haber una invitación `PENDIENTE` por usuario+proyecto a la vez (`UNIQUE` parcial en la migración `V9`, más validación en el service). Aceptar crea el `ProyectoMiembro` con el `rol` propuesto en la invitación (no el que tenía en el request original — no hay forma de cambiarlo después de invitar, hay que rechazar y volver a invitar). Se dispara una `Notificacion` normal al invitado (mismo mecanismo que las notificaciones de fase, no hay un tipo especial de notificación "invitación" — el frontend distingue por el texto del mensaje o correlaciona contra `GET /invitaciones`).

**[ACTUALIZACIÓN — 2026-09-08]** Hasta ahora una invitación `PENDIENTE` no se podía deshacer del lado de quien la mandó — solo aceptar/rechazar, y solo el invitado. Una invitación mandada por error quedaba ahí hasta que el otro la resolviera. Se agregó `DELETE /invitaciones/{id}` (borrado físico, no un tercer estado): mismo nivel de permiso que crearla (`esMiembroDeInvitacion`, análogo a `esMiembroDeEvidencia`/`esMiembroDeRiesgo` — resuelve el `proyectoId` de la invitación y delega en `esMiembro`), no exclusivo de quien la envió. Solo aplica sobre `PENDIENTE`; 409 (`InvitacionYaRespondidaException`, reutilizada) si ya fue aceptada o rechazada — no tiene sentido "cancelar" algo que ya se resolvió.

**`DELETE /proyectos/{id}/miembros/{usuarioId}`** ahora rechaza con 409 si es el **último miembro** del proyecto (`UltimoMiembroException`) — evita que un proyecto quede sin nadie que pueda volver a agregar gente. Este mismo endpoint, llamado con el propio `usuarioId`, es "salir del proyecto" — no hay (ni hace falta) un endpoint separado para eso.

**[ACTUALIZACIÓN — 2026-09-08] `PUT /proyectos/{id}/miembros/{usuarioId}` (cambiar rol) exige revisor y prohíbe auto-cambio.** Hasta ahora el `@PreAuthorize` era `esMiembro` — cualquier miembro, incluido un operativo, podía cambiarle el rol a cualquier otro (y a sí mismo). Pasó a `esRevisor`, igual que `POST`/`DELETE /proyectos/{id}` — coherente con que cambiar roles es una decisión de gestión del proyecto, no de contenido. Además, ni siquiera un revisor puede cambiarse su propio rol vía este endpoint (409, `CambioRolPropioException`) — tiene que pedírselo a otro revisor; evita que alguien se auto-degrade o auto-promueva sin que quede otra persona involucrada en la decisión, mismo espíritu de segregación de funciones que el guard de auto-bloqueo de SUPERADMIN, pero a nivel de rol de proyecto, no de rol de sistema. La restricción es solo sobre el propio usuario — un revisor sigue pudiendo cambiarle el rol a cualquier otro miembro, incluido otro revisor.

**[ACTUALIZACIÓN — 2026-09-04 (3)]** `GET /proyectos` gana los mismos dos filtros que `GET /usuarios` (misma sesión, mismo motivo: crece cada semestre y ya son varias páginas): `q` (texto libre, parcial, sin distinguir mayúsculas, contra `nombre` **o** `razonSocial` — mismo nombre de parámetro que en usuarios, a propósito, una sola convención de búsqueda en todo el sistema) y `estado` (`EstadoProyecto`). Ambos opcionales y combinables (AND); ausentes o vacíos, comportamiento igual que antes. Mismo criterio sobre acentos que en usuarios: no se resuelven (ver `NEXT_STEPS.md`).

Punto de seguridad, no solo de estilo: `ProyectoService.listar` se bifurca por rol (ADMINISTRADOR ve `findAll`, cualquier otro solo sus proyectos vía membresía). Los filtros se implementaron en **dos consultas separadas** (`ProyectoRepository.buscar` y `buscarPorMiembro`), cada una con los mismos filtros — nunca una sola query con el scoping de membresía condicionado a un parámetro que pudiera llegar `null`, que es lo que dejaría a un usuario normal viendo proyectos ajenos si ese condicional se escribe mal. Verificado con un test dedicado: un usuario no-superadmin que busca con `q` no ve un proyecto ajeno aunque su nombre matchee, mientras que SUPERADMIN sí lo ve.

Mismo cuidado técnico que en `UsuarioRepository.buscar`: el patrón `%texto%` se arma en Java antes de bindearlo, no con `CONCAT()`/`LOWER()` sobre el parámetro en la consulta — esa combinación dispara `function lower(bytea) does not exist` en Postgres cuando el parámetro es `null`.

`periodo` (ver el concepto arriba, nota `[ACTUALIZACIÓN — 2026-09-04 (4)]`) se sumó como tercer filtro con el mismo patrón `AND (:periodo IS NULL OR p.periodo = :periodo)` en las mismas dos consultas — comparación exacta, no parcial como `q`, porque agrupar por cohorte exige matchear `"2026-1"` completo, no "empieza con" o "contiene". `GET /proyectos/periodos` (valores distintos, sin nulos, descendente) sigue el mismo criterio de autoscoping por rol que el listado, con sus propias dos consultas (`listarPeriodosDistintos`/`listarPeriodosDistintosPorMiembro`).

### Fases y flujo de aprobación
| Método | Endpoint | Rol requerido |
|---|---|---|
| GET | `/fases/{id}` | Miembro |
| POST | `/fases/{id}/preparar` | Operativo |
| POST | `/fases/{id}/retirar` (desde el 2026-09-22) | Operativo |
| POST | `/fases/{id}/aprobar` | Revisor |
| POST | `/fases/{id}/observar` (body: comentario obligatorio) | Revisor |
| GET | `/fases/{id}/historial` | Miembro |

### Contenido de fases
| Método | Endpoint |
|---|---|
| GET / PUT | `/fases/{id}/entorno-externo` (incluye competidores anidados) |
| GET / PUT | `/fases/{id}/naturaleza-entidad` |
| GET / PUT | `/fases/{id}/alcance-objetivo` (incluye equipo del encargo anidado) |
| GET / PUT | `/fases/{id}/tiempo-recurso` (incluye sucursales y entregables anidados) |
| GET / PUT | `/fases/{id}/materialidad` |

Las listas hijas (competidores, equipo, sucursales, entregables) conviene manejarlas como **reemplazo completo** en el PUT del padre (borrar e insertar dentro de la transacción), no con endpoints CRUD individuales. Es más simple y calza con cómo funcionan esos formularios en la UI.

**[ACTUALIZACIÓN — 2026-09-09] `materialidad.porcentaje_seleccionado`/`porcentaje_desempeno` no podían guardar porcentajes decimales — bug encontrado desde el frontend.** Las dos columnas eran `NUMERIC(5,2)`, pero el valor viaja en fracción (0.015 = 1,5 %), como documenta el comentario de `MaterialidadService`. Con `scale = 2` una fracción solo puede representar porcentajes enteros: 0.015 (1,5 %) se guardaba como 0.02 (2 %), 0.0075 (0,75 %) como 0.01 (1 %). No era cosmético — 1,5 % es un porcentaje de materialidad estándar y la materialidad determina el tamaño de muestra y qué cuenta como incorrección, así que el redondeo cambiaba el resultado de la auditoría. Efecto colateral: como `valorCalculado` se calcula en el servicio a partir del valor **sin truncar** de la request, mientras que el porcentaje persistido sí quedaba truncado, la fila guardada terminaba siendo internamente contradictoria (ej. decía `porcentaje = 0.02` y `valorCalculado` = 1,5 % de la base, no 2 % de la base — cualquier lectura posterior, incluido el borrador del MPA, toma uno de los dos números y contradice al otro). Migración `V15__materialidad_porcentaje_precision.sql` amplía ambas columnas a `NUMERIC(5,4)` (cuatro decimales de fracción, no dos) y `Materialidad.java` actualiza `precision`/`scale` en las anotaciones `@Column` a juego — el contrato de la API no cambia, sigue siendo la misma fracción decimal. Las filas guardadas antes de esta migración quedan con el valor ya truncado por el bug; no hay forma de recuperar el original a partir de lo persistido.

**[ACTUALIZACIÓN — 2026-09-09] Riesgo transversal: la respuesta de un PUT puede no reflejar lo que realmente quedó persistido, si alguna columna es más angosta que el dato entrante.** Encontrado junto con el bug de arriba: `MaterialidadService.actualizar` devuelve la entidad **en memoria** después de `save()`, sin releer de la base — así que la respuesta del PUT hacía eco del valor sin truncar (0.015), aunque la fila en la base ya tuviera 0.02. El frontend sembraba su caché con esa respuesta y mostraba el valor correcto indefinidamente; el desvío solo aparecía al recargar con un GET nuevo. Ensanchar la columna (arriba) resuelve el caso puntual, pero el patrón en sí — `responder(entidad)` sin `refresh`/relectura — sigue existiendo en varios servicios de este módulo (`NaturalezaEntidadService` sí hace `entityManager.refresh(entidad)` antes de responder; no todos los demás lo hacen). No es un bug por sí solo — solo importa cuando una columna puede alterar silenciosamente el valor guardado (truncar escala, recortar longitud) — pero vale la pena tenerlo presente al agregar una columna nueva con una escala/longitud ajustada: si puede diferir de lo que manda el cliente, el servicio debería releer antes de responder, no solo devolver la entidad en memoria.

**[ACTUALIZACIÓN — 2026-09-09] `naturaleza_entidad.estructura_propiedad` pasó de `VARCHAR(60)` a `TEXT` — bug encontrado desde el frontend.** Sus dos hermanas de la misma tabla (`actividad_principal`, `principales_clientes`) ya eran `TEXT`; 60 caracteres no alcanzan para describir la estructura de propiedad de una sociedad ("Sociedad anónima con capital dividido en acciones ordinarias" son exactamente 60). Migración `V16__naturaleza_entidad_estructura_propiedad_text.sql`; `NaturalezaEntidad.java` pierde el `length = 60` de la anotación `@Column` (queda igual que sus hermanas). El frontend había puesto un parche (control de una línea con contador) sobre la columna vieja — con el cambio, puede volver a un textarea sin el límite.

### Evidencias (archivos)
| Método | Endpoint |
|---|---|
| POST | `/evidencias` (multipart: archivo + faseId + contexto + cicloId opcional) |
| GET | `/proyectos/{id}/evidencias?contexto=...&cicloId=...&faseId=...` (los tres filtros opcionales) |
| GET | `/evidencias/{id}/download` (devuelve signed URL de GCS) |
| DELETE | `/evidencias/{id}` (solo quien la subió; borrado lógico, no toca el archivo — V28, 2026-09-22) |

**[ACTUALIZACIÓN — 2026-08-31]** `evidencia.ciclo_id` (nullable, `ON DELETE SET NULL`) referencia un catálogo nuevo `ciclo_auditoria` (por proyecto), para emparejar cuestionarios (3.1) y flujogramas (3.2) del mismo ciclo de negocio sin obligar a que ambos existan. Aplica a cualquier contexto de `evidencia`, no solo esos dos. Ver `NEXT_STEPS.md` para el detalle de la migración `V6` y el módulo `ciclo`.

**[ACTUALIZACIÓN — 2026-09-04]** `GET /proyectos/{id}/evidencias` gana un tercer filtro opcional, `faseId`, a pedido del frontend: con `contexto=OTRO` presente en las 11 sub-fases (bloque "Documentos de respaldo"), el listado por proyecto sin este filtro devolvía los `OTRO` de todas las sub-fases mezclados y el frontend recortaba en memoria. Sin validación cruzada de que `faseId` pertenezca al `proyecto` del path — un `faseId` de otro proyecto simplemente no matchea ninguna fila (lista vacía), el control de acceso real sigue siendo `@PreAuthorize esMiembro` sobre el proyecto del path.

### Ciclos de auditoría (catálogo por proyecto)
| Método | Endpoint |
|---|---|
| GET / POST | `/proyectos/{id}/ciclos` |
| PUT / DELETE | `/ciclos/{id}` |

**Nota para la UI (3.1 Cuestionarios / 3.2 Flujogramas):** el catálogo de ciclos es **uno solo por proyecto, compartido** entre ambas pantallas — no un selector distinto por cada una. Ambas deben consumir el mismo `GET /proyectos/{id}/ciclos` y ofrecer la misma opción de "+ Nuevo ciclo" (`POST /proyectos/{id}/ciclos`). Un ciclo creado desde Cuestionarios (p. ej. "Ventas") tiene que aparecer tal cual en el selector de Flujogramas, y viceversa — si cada pantalla mantuviera su propio catálogo, los nombres divergirían ("Ventas" vs "Ingresos") y se pierde la razón de ser de `ciclo_id`: emparejar el cuestionario y el flujograma del mismo ciclo de negocio. El orden natural (3.1 antes de 3.2 en el catálogo de fases) ayuda a que el selector no llegue vacío la primera vez, pero no es una dependencia dura — ninguna de las dos pantallas está bloqueada por el estado de la otra (ver "Máquina de estados de fases"), así que el botón "+ Nuevo ciclo" debe estar disponible en las dos.

### Riesgos (fase 4.3)
| Método | Endpoint |
|---|---|
| GET / POST | `/fases/{id}/riesgos` |
| PUT / DELETE | `/riesgos/{id}` |
| POST | `/fases/{id}/riesgos/sugerencias-ia` |
| GET | `/fases/{id}/riesgos/mapa-calor` |

### Muestreo (fase 4.2) — el flujo más complejo

**[ACTUALIZACIÓN 2026-09-30, V39] Contrato reemplazado.** Auditoría pidió reproducir el muestreo como CaseWare IDEA
(*Random Record Sampling*): tamaño + semilla + rango de registros + duplicados sí/no, y con la misma población el
sorteo da los mismos registros. Las partidas específicas no entran al sorteo. Se retiró la MUS de la NIA 530 (V26/V27:
intervalo, factor de confiabilidad, arranque aleatorio) y `/confirmar`. Hay **varios muestreos por fase**, y cada uno
se direcciona por su id. Detalle y motivos en `NEXT_STEPS.md` (2026-09-30, V39); contrato en `GUIA_FRONTEND.md` del
frontend.

**[ACTUALIZACIÓN 2026-10-04, V46] Marcas de «Completo».** Los apartados de las fichas de texto (1.1, 1.2 y 2.1) se
marcan como completos a mano (`apartado_completo`, `/fases/{id}/apartados`), con quién y cuándo, y una huella del
contenido que pone el frontend: si el contenido cambia, la marca deja de valer sola. Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN 2026-10-02, V45] Población filtrable y ordenable.** La tabla de la población del muestreo se busca,
se filtra por cualquier columna (texto o número, combinables) y se ordena por cualquier columna, en el servidor
(`PoblacionConsulta`, sobre el JSONB `datos`). `muestreo.columnas_numericas_poblacion` dice cuáles columnas son
numéricas. Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN 2026-10-02, V44] Notificaciones con autor.** Cada notificación guarda quién hizo la acción
(`notificacion.actor_id`, el usuario de la sesión cuando se generó) y la respuesta lo trae como `actorId`/`actorNombre`.
Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN 2026-10-01, V43] Enfoque y justificación del nivel.** 2.1 suma «Enfoque de la auditoría»
(`alcance_objetivo.enfoque_auditoria`) y 4.3 la justificación del nivel de riesgo (`riesgo.justificacion_nivel`): por
qué ese impacto y esa probabilidad. La IA de riesgos también la propone. «Estrategia de control» se muestra como
«Estrategia de auditoría»; el campo no cambió. Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN 2026-10-01] Nombres de archivo.** El nombre que manda el navegador ya no se usa tal cual en la
ruta de almacenamiento: `NombreArchivoSeguro` deja solo el último segmento (un `../` armado a mano escribía fuera de la
carpeta), y el almacenamiento local rechaza cualquier ruta fuera de su base. La subida genérica de evidencias no acepta
la población del muestreo ni el MPA, que tienen su propio endpoint. Detalle en `NEXT_STEPS.md`.

**[ACTUALIZACIÓN 2026-10-01] CSV.** La población también se puede cargar desde un CSV: se convierte en un libro de
una hoja al entrar (`CsvComoExcel`) y el resto del flujo no cambia. La evidencia guarda el CSV original.

**[ACTUALIZACIÓN 2026-10-01, V42] Poblaciones de cualquier tipo.** Cada registro guarda además la fila completa del
Excel (`poblacion_elemento.datos`) y el muestreo los nombres de las columnas y qué columna cumple cada papel; las
pantallas y el Excel del resultado los muestran con su nombre. Se saltan y avisan las filas de total con rótulo, se
completan las celdas combinadas, se aceptan más monedas y el cero contable «-», y la importación va por lotes. Detalle
en `NEXT_STEPS.md`.

| Método | Endpoint | Paso |
|---|---|---|
| GET / POST | `/fases/{id}/muestreos` | lista / crea un muestreo (con nombre) |
| POST | `/fases/{id}/muestreos/vista-previa` | 1 — vista previa cruda del Excel, sin persistir |
| GET / PUT / DELETE | `/muestreos/{id}` | 2 — parámetros del sorteo y ficha de la prueba |
| POST / GET | `/muestreos/{id}/poblacion` | 1 — importa (saldo opcional, registros numerados 1..N) / lista paginada |
| POST | `/muestreos/{id}/partidas-especificas` | 1 — reemplazo completo del conjunto |
| GET | `/muestreos/{id}/observaciones`, `/observaciones.txt` | 1 — reglas fijas sobre la población, y su detalle descargable |
| POST | `/muestreos/{id}/ejecutar` | 2 — el sorteo (`java.util.Random(semilla)`; sin semilla, se genera y se guarda) |
| GET | `/muestreos/{id}/resultado` | 3 — parámetros que lo reproducen + registros |
| GET | `/muestreos/{id}/resultado.xlsx` | 3 — el mismo resultado como papel de trabajo en Excel (muestra, ficha, población) |

### MPA (fase 5.2 — 5.1 "Programas de auditoría" sube directo por `/evidencias`, ver adenda de la fase 5 en `NEXT_STEPS.md`)
| Método | Endpoint |
|---|---|
| GET | `/fases/{id}/mpa` (estado + advertencia de sub-fases anteriores en "Por iniciar") |
| GET | `/fases/{id}/mpa/borrador` (**genera .docx** al vuelo compilando fases previas, POI XWPF, sin persistir) |
| POST | `/fases/{id}/mpa/final` (sube versión final) |

### Otros
| Método | Endpoint |
|---|---|
| GET / POST / PUT / DELETE | `/proyectos/{id}/hallazgos` y `/hallazgos/{id}` |
| GET | `/diccionario` (plantillas, normativa, videos) |
| POST / DELETE | `/diccionario` (solo ADMINISTRADOR) — **[ACTUALIZACIÓN — 2026-09-08]** ver nota abajo sobre `download` |
| GET | `/notificaciones` |
| PATCH | `/notificaciones/{id}/leer` |
| GET / POST | `/proyectos/{id}/evaluaciones` (nota del docente) — **[ACTUALIZACIÓN — 2026-09-08] ambos exigen revisor**, ver nota abajo |

**[ACTUALIZACIÓN — 2026-09-08] `GET /proyectos/{id}/evaluaciones` pasó de `esMiembro` a `esRevisor`.** Antes cualquier miembro del proyecto (incluido un operativo) podía leer las notas de todo el equipo llamando a la API directo — un estudiante veía la evaluación de sus compañeros. Es un fix de privacidad, no de funcionalidad: el `POST` ya exigía revisor desde el diseño original, el `GET` se había quedado con el chequeo genérico de membresía por descuido.

**[ACTUALIZACIÓN — 2026-09-08] `POST /proyectos/{id}/evaluaciones` con un `usuarioId` que no existe ahora responde 404, no 500.** `evaluacion.usuario_id` tiene FK a `usuario(id)` sin `ON DELETE`; el servicio insertaba directo y dejaba que Postgres rechazara la fila con una `DataIntegrityViolationException` sin controlar. `EvaluacionService.calificar` valida existencia primero (mismo patrón que `ProyectoService.validarUsuarioExiste`).

**[ACTUALIZACIÓN — 2026-09-08] `GET /diccionario/{id}/download` bajaba el archivo sin extensión.** El `Content-Disposition` usaba `documento.getNombre()` (el nombre visible que eligió quien subió el archivo, ej. "Plantilla del MPA") tal cual, sin ninguna extensión — el archivo descargado quedaba sin `.pdf`/`.docx`/etc. y el sistema operativo no sabía con qué abrirlo. Se agregó la columna `diccionario_documento.nombre_archivo_original` (migración `V14`, nullable), que guarda el nombre real del multipart al subir (`archivo.getOriginalFilename()`); `descargar()` arma el nombre de descarga como `nombre + "." + extensión-del-original`. Filas `DOCUMENTO` subidas antes de esta migración no tienen esa columna poblada — para esas, la descarga sigue igual que antes (sin extensión), no rompe nada retroactivamente.

---

## 11. Estructura de paquetes sugerida

Monolito **modular**: paquetes por módulo de negocio, con las capas dentro de cada módulo. Esto mantiene la arquitectura en capas exigida, pero con fronteras de dominio claras.

```
bo.edu.ucb.saducb
├── SadUcbApplication.java
├── config/
│   ├── SecurityConfig.java
│   ├── CorsConfig.java
│   ├── GcsConfig.java
│   ├── RestClientConfig.java      (cliente del servicio de IA)
│   └── OpenApiConfig.java
├── security/
│   ├── JwtService.java
│   ├── JwtAuthenticationFilter.java
│   ├── ProyectoSecurity.java       ← el bean del RBAC dinámico
│   └── CustomUserDetails.java
├── common/
│   ├── exception/                  (GlobalExceptionHandler + excepciones de dominio)
│   ├── dto/                        (ApiResponse, PageResponse)
│   └── audit/                      (@Auditable + aspecto que escribe auditoria_log)
├── shared/
│   ├── storage/StorageService.java        (GCS: subir, signed URL, borrar)
│   ├── notificacion/NotificacionService.java
│   └── ia/IaClient.java                   (HTTP al microservicio Python)
└── modules/
    ├── seguridad/       (usuario, token_revocado)
    ├── proyecto/        (proyecto, proyecto_miembro)
    ├── fase/            (fase, fase_historial + máquina de estados)
    ├── evidencia/
    ├── conocimiento/    (entorno_externo + competidores, naturaleza_entidad)
    ├── alcance/         (alcance_objetivo + equipo_encargo, tiempo_recurso + hijas)
    ├── riesgo/          (materialidad, riesgo, mapa de calor)
    ├── muestreo/        (muestreo, poblacion_elemento, muestreo_elemento)
    ├── hallazgo/
    ├── mpa/             (mpa + generación docx)
    ├── diccionario/
    └── evaluacion/
```

Cada módulo contiene: `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `mapper/`.

---

## 12. Plan de trabajo sugerido (~14 semanas)

| Sprint | Semanas | Entregable |
|---|---|---|
| **0 — Setup** | 1 | Repo, Spring Initializr (Boot 4.1 + Java 21), Docker Compose local (Postgres 18 + pgvector), Flyway con el baseline, CI básico, healthcheck |
| **1 — Seguridad** | 1.5 | JWT (login/registro/logout/refresh), `token_revocado`, CRUD de usuarios, guard de SUPERADMIN |
| **2 — Proyectos y RBAC** | 1.5 | CRUD proyectos, miembros, **seeding de las 10 fases**, `ProyectoSecurity`, dashboard |
| **3 — Motor de flujo** | 2 | Máquina de estados completa, `fase_historial`, desbloqueo secuencial, notificaciones, `auditoria_log` vía AOP |
| **4 — Contenido fases 1 y 2** | 2 | Los 4 formularios con sus listas hijas + `StorageService` (GCS) + subida de evidencias |
| **5 — Riesgos y materialidad** | 2 | Materialidad con cálculo, matriz de riesgos, mapa de calor, **primera integración con el servicio de IA** |
| **6 — Muestreo** | 2 | Parseo de Excel, candidatos IA, cálculo del muestreo, resultado, confirmación |
| **7 — MPA y cierre** | 2 | Generación del .docx, subida de final y programas, diccionario, hallazgos, evaluación |
| **8 — Hardening** | resto | Tests, despliegue a Cloud Run, documentación, pruebas con usuarios reales |

**Recomendación fuerte:** haz el despliegue a Cloud Run **al final del Sprint 1**, no al final del proyecto. Un "hola mundo" autenticado corriendo en producción temprano elimina el riesgo de descubrir problemas de infraestructura en noviembre.

---

## 13. Consideraciones técnicas y trampas conocidas

### Dinero y cálculos
Usa **`BigDecimal` siempre**, nunca `double` ni `float`, para presupuestos, saldos, materialidad y montos de población. Un error de redondeo en un sistema de auditoría es especialmente vergonzoso.

### Fechas y zona horaria
La BD usa `TIMESTAMPTZ`. Configura la JVM en UTC (`-Duser.timezone=UTC`) y deja que el frontend convierta a `America/La_Paz`. No hagas conversiones manuales en el backend.

### Concurrencia
Varios miembros del equipo pueden editar el mismo proyecto simultáneamente. Agrega `@Version` (bloqueo optimista) a las entidades de contenido editable y maneja `OptimisticLockException` devolviendo `409 Conflict` con un mensaje claro.

**[ACTUALIZACIÓN — 2026-09-07] El `@Version` existía desde Sprint 4 pero no servía en la práctica.** Las cuatro entidades de contenido (`EntornoExterno`, `NaturalezaEntidad`, `AlcanceObjetivo`, `TiempoRecurso`) ya tenían `@Version` sobre `actualizado_en`, y `GlobalExceptionHandler` ya traducía `OptimisticLockingFailureException` a 409 — pero ningún `*Request` mandaba la versión que estaba editando, así que cada `PUT` recargaba la entidad fresca y solo chocaba si dos escrituras coincidían literalmente en vuelo (nunca, en la práctica: dos personas editando la misma sub-fase con minutos de diferencia simplemente pisaban el trabajo de la otra en silencio). Se cerró el circuito: los cuatro `*Response` devuelven `version` (el `actualizado_en` real, releído de la fila después de guardar — ver nota de precisión abajo) y los cuatro `*Request` la reciben de vuelta como campo opcional `version` (`OffsetDateTime`, nullable). Si llega no-nula y no coincide con la versión actual de la fila, el servicio lanza `OptimisticLockingFailureException` a mano **antes de tocar cualquier dato** — incluidas las listas hijas de 1.1/2.1/2.2, que se borran e insertan de nuevo en cada guardado y quedarían destruidas si el conflicto se detectara después de escribir. `version: null` (u omitido) nunca compara, a propósito: cubre tanto el primer `PUT` de una fase que todavía no tiene fila como cualquier cliente que no conozca el campo.

**Detalle de implementación no obvio: hubo que releer la entidad desde la base después de guardar.** Postgres redondea `TIMESTAMPTZ` a microsegundos, pero el `OffsetDateTime` que Hibernate genera en memoria para el nuevo valor de `@Version` puede traer más precisión (el reloj de la JVM en Windows dio 7 dígitos decimales en las pruebas). Si el `Response` devolviera ese valor tal cual, no coincidiría con lo que una petición futura lee de la fila real — el segundo `PUT` fallaría con 409 aunque mandara exactamente la versión que el primero acababa de devolver. Se agregó `@PersistenceContext EntityManager` a los cuatro servicios y, tras `saveAndFlush(...)`, un `entityManager.refresh(entidad)` para forzar la relectura real antes de armar la respuesta.

### Manejo de errores — nunca exponer trazas de stack al cliente
**[ACTUALIZACIÓN — 2026-09-07]** Varios bugs reales de esta sesión (`DELETE /proyectos/{id}` con FK rotas, `PasswordSeguraValidator` contando caracteres en vez de bytes) terminaban en un 500 con la excepción real (`DataIntegrityViolationException`, `IllegalArgumentException`) filtrada al cliente, porque `GlobalExceptionHandler` no tenía un manejador genérico — cualquier excepción sin `@ExceptionHandler` propio caía en el manejo por defecto de Spring. Se agregó un `@ExceptionHandler(Exception.class)` al final de la clase (el menos específico, así que Spring solo lo usa cuando ningún otro handler más específico aplica): loguea la excepción completa server-side (`log.error`) y devuelve al cliente un `ProblemDetail` 500 genérico, sin mensaje ni traza de la excepción real. Arreglar la causa de raíz de un 500 puntual no exime de esto — es la red que evita que el *próximo* bug no controlado repita el mismo problema.

**[ACTUALIZACIÓN — 2026-09-08] Efecto colateral del catch-all: excepciones estándar de Spring MVC que antes tenían su propio status por defecto empezaron a caer en el 500 genérico.** `GlobalExceptionHandler` no extiende `ResponseEntityExceptionHandler`, así que el manejo integrado de Spring para excepciones como `HttpMediaTypeNotSupportedException` (415), `MissingServletRequestParameterException` (400) o `MethodArgumentTypeMismatchException` (400) nunca se aplica — sin un `@ExceptionHandler` propio, el catch-all de arriba las captura igual que cualquier bug real y responde 500. Encontrado en `POST /diccionario` (multipart sin `Content-Type` correcto, sin campos requeridos, o con `categoria` fuera del enum, los tres daban 500 en vez de 400), pero es un problema de la clase, no del endpoint — se agregaron los tres `@ExceptionHandler` correspondientes, mapeados a 400. Si aparece un nuevo caso de "excepción estándar de Spring cayendo en el 500 genérico", el arreglo es agregar su propio handler acá, no asumir que el catch-all ya la cubre bien.

### Enumeración de correos — decisión tomada, no defecto olvidado

**[DECIDIDO — 2026-09-21]** `POST /auth/register` responde "Ya existe un usuario registrado con el email: X", así que cualquiera, **sin cuenta**, puede averiguar qué direcciones están registradas probándolas de a una. Se decidió **dejarlo así**, y conviene que el motivo esté escrito porque es de las cosas que un tribunal pregunta:

- **No son dos casos iguales.** Invitar a alguien a un proyecto también revela si existe la cuenta ("No existe una cuenta con el correo: X"), pero ese endpoint exige estar autenticado **y** ser miembro del proyecto (`@PreAuthorize("@proyectoSecurity.esMiembro(...)")`), así que no es enumeración anónima; y el mensaje hace falta, o las invitaciones a correos inexistentes fallarían en silencio. La exposición real es solo el registro, que es `permitAll`.
- **Reescribir el mensaje no lo arregla.** Sin servicio de correo, avisarle a quien ya tiene cuenta y ocultárselo a quien enumera son objetivos contradictorios. La solución estándar —aceptar el registro y mandar un correo diciendo "alguien intentó registrarse con tu dirección"— depende justamente de lo que no existe (punto abierto 8 de §14). Un mensaje genérico degradaría la pantalla sin cerrar nada: el 409 se sigue distinguiendo del 400 de validación por el status, no por el texto.
- **La mitigación real es limitar intentos por IP**, y pertenece a la infraestructura (Cloud Run, balanceador, Cloud Armor), no al código: un filtro propio complicaría la suite de tests —que hace login constantemente— y un limitador en memoria no sirve con más de una instancia. Anotado como tarea del despliegue en `NEXT_STEPS.md`.
- **El caso que más importa ya está bien resuelto:** `POST /auth/login` responde "Email o contraseña incorrectos" tanto si el correo no existe como si la contraseña no coincide, así que el login no distingue una cosa de la otra.

### Parseo del Excel de población
Usa Apache POI. El mockup muestra 247 registros, pero un estudiante podría subir un archivo con decenas de miles de filas. Lee en modo streaming (`XSSFReader` + SAX, o `SXSSF` para escritura), impón un **límite máximo de filas** configurable, y valida columnas esperadas antes de insertar. Inserta con `batch_size` configurado en Hibernate.

### Generación del .docx del MPA
Apache POI (XWPF) o docx4j. El enfoque más mantenible es **plantilla con marcadores**: un `.docx` base con placeholders (`{{razon_social}}`, `{{objetivo_principal}}`, etc.) que el backend rellena. Así el docente puede ajustar el formato sin tocar código. El mockup indica que el borrador debe compilar toda la información de fases anteriores y dejar espacios vacíos donde falte.

**[ACTUALIZACIÓN — Sprint 7B, 2026-09-01]:** implementado sin plantilla subida — nunca llegó una plantilla en blanco con marcadores. En su lugar se analizaron dos MPA reales que el usuario proporcionó y se construye el `.docx` **programáticamente** con Apache POI XWPF (`MpaBorradorGenerator`), sección por sección, sin depender de un archivo de plantilla externo. El resultado sí compila fases anteriores y deja placeholders `(pendiente)` donde falte información, tal como pedía este mockup. Se genera al vuelo en cada `GET`, no se persiste como `evidencia`. Ver `NEXT_STEPS.md`, sección histórica del Sprint 7B, para el detalle completo de qué sección sale de qué tabla.

**[ACTUALIZACIÓN — 2026-09-01]:** se evaluó incrustar automáticamente las imágenes de los flujogramas (3.2) dentro del `.docx` generado — es una práctica real de auditoría (documentan el conocimiento del control interno, NIA 315), y Apache POI sí puede insertar imágenes con `addPicture(...)`. Se descartó: solo funcionaría para los subidos en PNG/JPEG, no para PDF/Word (habría que rasterizar, librería extra) — complejidad no justificada para algo que tampoco estaba formalizado en el documento de tesis. En su lugar, `controlInterno()` en `MpaBorradorGenerator` agrega un apartado sin numerar **"Anexo: Flujogramas de ciclos de negocio"**: lista cada flujograma subido (`nombreArchivo` + nombre del ciclo, o "sin ciclo asignado") como placeholder tipo checklist (`☐ archivo.png (ciclo: Ventas)`), con instrucción de pegar la imagen a mano si es PNG/JPEG o adjuntarla aparte si es PDF/Word, antes de subir la versión final. `MpaBorradorService` arma esa lista resolviendo `evidencia.ciclo_id` contra `CicloAuditoriaRepository`.

Mismo criterio aplicado al **mapa de calor de riesgos** (4.3): el backend nunca genera esa imagen (solo la grilla cruda vía `GET /riesgos/mapa-calor`, ver sección de Riesgos), así que se agregó `ContextoEvidencia.ANALISIS_RIESGO` (existía en el enum desde el baseline, sin usar hasta ahora) como el contexto de evidencia para que el frontend suba la imagen exportada del mapa de calor. `valoracionDeRiesgo()` en `MpaBorradorGenerator` agrega, después de la tabla de riesgos, el apartado sin numerar **"Anexo: Mapa de calor de riesgos"** — mismo estilo checklist, sin ciclo (el análisis de riesgo no se organiza por ciclo de negocio).

### Google Cloud Storage
- Nunca guardes bytes en la BD; solo la ruta del objeto en `evidencia.url_storage`.
- Descargas vía **signed URLs V4** con expiración corta, no proxy a través del backend.
- Valida MIME type y tamaño máximo antes de subir.
- Usa un bucket por ambiente (`sad-ucb-dev`, `sad-ucb-prod`) y estructura de rutas `proyecto/{id}/fase/{codigo}/{uuid}-{nombre}`.

### Cloud Run y arranque en frío
Cloud Run escala a cero. Una app Spring Boot tarda en arrancar. Opciones: configurar `min-instances: 1` (cuesta más pero elimina el problema) o evaluar compilación nativa con GraalVM (más complejo). Para un sistema con usuarios concurrentes en clase, `min-instances: 1` es probablemente lo correcto.

### Testing
Usa **Testcontainers** con una imagen de PostgreSQL que incluya pgvector (`pgvector/pgvector:pg18`). Prioriza tests de integración sobre la máquina de estados de fase y sobre el RBAC dinámico — son las dos áreas donde un bug es más costoso y más difícil de detectar manualmente.

### Manejo de errores
Spring 6+ trae `ProblemDetail` (RFC 7807) integrado. Úsalo desde el inicio con un `@RestControllerAdvice`; es más limpio que inventar un formato propio y el frontend lo consume igual de fácil.

---

## 14. Puntos abiertos a confirmar con los tutores

Ninguno bloquea el arranque del desarrollo, pero conviene resolverlos antes de llegar al sprint correspondiente:

1. ~~**Fórmula exacta del muestreo (Sprint 6).**~~ **Resuelto el 2026-09-22.** Se implementó el modelo de la NIA 530 completo: el intervalo es `(materialidad de ejecución − incorrección esperada × factor de expansión) / factor de confiabilidad`, y el factor de confiabilidad se **deriva** del riesgo valorado en 4.3 en vez de teclearse (`-ln(riesgo de aceptación incorrecta)`, la tabla del AICPA). El tamaño sigue siendo el del mockup, con la población sujeta a muestreo calculada a partir de los datos importados en vez de tecleada. Ver `ModeloMuestreoMum` y la migración `V26__muestreo_nia_530.sql`. Queda **pendiente de validar con el Dr. Mendoza** el mapeo de niveles de riesgo a porcentajes (alto 100 %, moderado 60 %, bajo 30 %) y el 50 % que se asigna a otros procedimientos sustantivos: son los valores habituales de la literatura, pero es criterio profesional y está en un solo lugar del código por si hay que moverlo. **[ACTUALIZACIÓN 2026-09-30] Superado:** auditoría pidió un muestreo aleatorio simple con semilla, como IDEA, y la MUS se retiró (`V39`). Sin fórmula de tamaño: el tamaño lo decide el auditor. Ya no queda nada que validar sobre el mapeo de riesgos a porcentajes.

2. **Regla de redondeo de la materialidad (Sprint 5).** El mockup muestra un valor calculado de 14.813 redondeado a 15.000. ¿Redondeo al millar más cercano? ¿Hacia arriba siempre? ¿Configurable?

3. **Definición del "Progreso %"** que muestra la página principal del proyecto. ¿Es el porcentaje de sub-fases aprobadas dentro de la fase padre? ¿O de campos llenados? El mockup muestra 100% junto a "En revisión", lo que sugiere que mide "contenido completado", no "aprobado". **[ACTUALIZACIÓN — Sprint 2]:** implementado provisionalmente como % de sub-fases en estado `APROBADO` dentro de la fase padre, como placeholder. **[RESUELTO — 2026-09-03, decisión del usuario]:** justo por lo que decía el mockup (100% + "En revisión" es imposible si mide aprobación — 100% aprobado implicaría el padre entero cerrado), se cambió a **% de sub-fases con contenido cargado** (`estado != null`, es decir que ya pasaron por `PREPARADO` al menos una vez — cuenta `PREPARADO`, `APROBADO` y `OBSERVADO` por igual). `ProyectoService.obtenerFasesIndice`. No hubo confirmación formal de los tutores, pero la evidencia del propio mockup ya apuntaba a esta lectura — mencionarlo así en la tesis si hace falta justificarlo.

4. ~~**¿Un revisor puede desaprobar una fase ya aprobada?** Afecta si `APROBADO` es un estado terminal o reversible, y por tanto el bloqueo de escritura.~~ **[RESUELTO — Sprint 3, 2026-08-20, decisión del usuario, no de los tutores]:** No, `APROBADO` es terminal. No existe endpoint para desaprobar. Ver sección 6 arriba y la tabla de decisiones en `NEXT_STEPS.md`.

5. ~~**¿Se conserva el campo "Conclusión" de los cuestionarios CI?** El mockup obsoleto tenía un texto de conclusión por ciclo. Como ahora es solo subida de archivos, ¿esa conclusión se escribe dentro del documento subido, o hace falta un campo de texto en la pantalla 3.1?~~ **[CERRADO — 2026-09-03, la pregunta quedó obsoleta]:** la premisa era el cuestionario estructurado Sí/No/N-A del mockup original, que nunca se construyó así — 3.1 terminó siendo subida de archivos genérica, igual que 3.2 (ver §6 y la adenda de `ciclo_auditoria`), sin ningún campo de texto propio en el backend. Si la conclusión del ciclo hace falta como texto, se escribe dentro del documento subido — no hay lugar para eso en el esquema actual.

6. **Escala de la nota en `evaluacion`.** Está como `NUMERIC(4,2)`. ¿0–100? ¿0–7? Definir y agregar CHECK constraint.

7. ~~**¿Se pueden eliminar proyectos?** Actualmente hay `ON DELETE CASCADE` en las tablas hijas, pero no hay endpoint de borrado ni política definida. En un sistema con propósito de evaluación académica, probablemente no deberían borrarse.~~ **[RESUELTO — Sprint 2, decisión del usuario, contraria a la sospecha original de este documento; matizado 2026-09-07]:** Sí se pueden eliminar. `DELETE /api/v1/proyectos/{id}` está implementado, restringido a revisores del proyecto (`esRevisor`). El `ON DELETE CASCADE` del esquema **no** se apoyaba en esto tal cual, como decía la respuesta original — `notificacion`/`auditoria_log`/`rag_consulta_log` no cascadeaban en el baseline y volvían imborrable cualquier proyecto con actividad (500 crudo), arreglado recién en `V11__proyecto_delete_fk.sql`. Y desde esa misma fecha, la política sí quedó definida: un proyecto con alguna fase `APROBADO` no se puede borrar — ver la nota `[ACTUALIZACIÓN — 2026-09-07]` en la sección de Proyectos, arriba.

8. **Notificaciones: ¿solo in-app o también por correo?** El diseño actual solo contempla in-app (tabla `notificacion`). Agregar email implica un proveedor SMTP y más costo/complejidad. **[ACTUALIZACIÓN — 2026-09-20]** Sigue sin resolverse, pero dejó de bloquear el caso que más dolía. Que no haya correo significaba que no podía existir un "olvidé mi contraseña", y por lo tanto que una contraseña perdida era una cuenta perdida. El reemplazo es manual y deliberado: un ADMINISTRADOR restablece la contraseña, el sistema genera una temporal y se la entrega en pantalla para que se la comunique por fuera, y la persona está obligada a cambiarla al entrar (ver la nota del 2026-09-20 en §10). Si algún día hay SMTP, ese endpoint se puede mantener tal cual y sumarle el envío — la marca `password_temporal` ya es lo que haría falta para un enlace de recuperación.

9. ~~**Límites de miembros por proyecto.** ¿Mínimo un revisor y un operativo? ¿Máximos? Afecta las validaciones al crear proyecto.~~ **[RESUELTO — 2026-09-03, decisión del usuario]:** sin máximo (ninguna razón de dominio para un tope). Sin mínimo tampoco **en la creación** — un proyecto puede arrancar con un solo miembro y balancearse después por invitación (módulo `invitacion`), a propósito para no chocar con ese flujo. Pero si el proyecto **ya llegó** a tener al menos un revisor (GERENTE/SUPERVISOR) y un operativo (SENIOR/JUNIOR) — necesarios para que `preparar`/`aprobar` fases sea posible sin depender de SUPERADMIN — no se puede quitar ni degradar al último de cualquiera de los dos: `ProyectoService.validarBalanceMinimo`, llamado desde `eliminarMiembro` y `cambiarRolMiembro`, 409 (`BalanceMinimoRolException`) si rompería el balance.

---

## 15. Convenciones del proyecto

- **Idioma del código:** nombres de tablas y columnas en español (ya definido en el SQL). Mantén las entidades y DTOs en español para que calcen 1:1. Comentarios y documentación en español.
- **[ACTUALIZACIÓN — 2026-09-07, convención de idioma] Español neutro (tuteo) en todo mensaje de error de cara al usuario, nunca voseo.** El frontend muestra el `detail` de `ProblemDetail` tal cual, sin reescribirlo, y la interfaz entera está en español neutro por decisión explícita del proyecto ("Ingresa", "Regístrate", "Tienes"). Un mensaje del backend en voseo ("Podés", "Vos") se notaría como un registro distinto dentro de la misma pantalla. Esto es específicamente sobre **texto que llega al usuario** (mensajes de excepción, `message()` de anotaciones de validación) — no aplica a comentarios de código ni a este documento, que sí usan voseo como convención de escritura entre el usuario y Claude Code. Detectado primero en los tres mensajes de `AutoBloqueoSuperadminException`, corregidos ese mismo día. **[ACTUALIZACIÓN — 2026-09-21]** Volvió a pasar, y conviene que quede anotado porque desmiente lo que decía esta nota ("única vez que se coló"): el módulo de restablecimiento de contraseña nació con voseo en tres textos de cara al usuario —el diálogo de confirmación del frontend ("*vas a tener que comunicársela vos*"), el 409 de cuenta propia ("*por acá*") y el aviso al afectado—, y **no lo atrapó ninguna comprobación: lo vio el usuario leyendo la pantalla**. Confirma lo que la nota ya advertía, así que vale subrayarlo: no hay test ni lint que cubra esto, la convención se sostiene solo con revisión deliberada, y el riesgo es más alto justo donde más texto nuevo hay. Revisar todo literal de mensaje al cerrar un módulo, incluidos los de `NotificacionService`, que son fáciles de olvidar porque no son errores. **[ACTUALIZACIÓN — 2026-09-21]** Hay un tercer caso, y no era un literal escrito a mano: los mensajes de **Bean Validation** (`@Size`, `@NotBlank`) los traduce Hibernate Validator según el header `Accept-Language` de quien llama, con el idioma de la JVM como respaldo. O sea que la convención se rompía sin que nadie escribiera una sola palabra en inglés, y **en una máquina de desarrollo en español no se notaba**: el respaldo era el idioma correcto por casualidad. En Cloud Run, que arranca en inglés, habría salido en inglés siempre. Fijado en español en `config/ValidacionConfig.java`, con un test que manda `Accept-Language: en-US` a propósito. Moraleja para esta convención: no alcanza con revisar lo que uno escribe, hay que revisar también lo que el framework escribe por uno.
- **Versionado de API:** `/api/v1/...` desde el inicio.
- **Commits:** Conventional Commits (`feat:`, `fix:`, `refactor:`, `docs:`) — facilita generar el changelog para la documentación de tesis.
- **Ramas:** `main` (desplegable) + ramas de feature. Con un solo desarrollador no hace falta más ceremonia.
- **Documentación de API:** springdoc-openapi, expuesta en `/swagger-ui.html`. Sirve además como anexo del documento de tesis. **[ACTUALIZACIÓN — 2026-09-22]** Solo existe en el perfil `dev`: fuera de él está apagada (`springdoc.*.enabled: false` en `application.yaml`) y responde 404, porque en producción le entregaría a cualquiera el mapa completo de la API. **Para el anexo de la tesis no cambia nada**: se genera en local, con el backend arrancado en `dev`, desde `/v3/api-docs`. Si hiciera falta en un entorno real, se enciende a propósito con `SPRINGDOC_API_DOCS_ENABLED` y `SPRINGDOC_SWAGGER_UI_ENABLED`. Detalle en la sección Seguridad del `README.md`.

---

## 16. Primer prompt sugerido para Claude Code

> Voy a desarrollar el backend del sistema SAD-UCB. Lee `HANDOFF.md` en la raíz del repo — contiene todo el contexto del proyecto, la arquitectura, las reglas de negocio y el plan de trabajo. El esquema de base de datos definitivo está en `sad_ucb_postgresql.sql` y debe usarse verbatim como baseline de Flyway (`ddl-auto: validate`, nunca `update`).
>
> Empecemos por el Sprint 0: inicializa el proyecto Spring Boot 4.1 con Java 21, configura Flyway con el baseline, levanta un Docker Compose con PostgreSQL 18 + pgvector para desarrollo local, y deja un healthcheck funcionando. No generes todavía entidades ni controllers — primero quiero la base sólida y corriendo.

Después de eso, avanza sprint por sprint. Un consejo práctico: **no le pidas a Claude Code que genere las 28 entidades de golpe.** Ve módulo por módulo, verificando que cada uno compila y tiene tests antes de pasar al siguiente. Es más lento en apariencia pero mucho más rápido en la práctica, porque los errores no se acumulan.
