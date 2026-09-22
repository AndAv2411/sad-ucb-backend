# SAD-UCB Frontend

Este es el frontend del **Sistema de Auditoría Digital UCB (SAD-UCB)**, trabajo dirigido de Andrés Mauricio Avilés Camacho (Ingeniería de Sistemas, Universidad Católica Boliviana). El backend es un proyecto Spring Boot separado, ya implementado, en otro repositorio en esta misma máquina.

## Stack (decisión ya cerrada, `HANDOFF.md` §2 del backend — no reabrir esta discusión)

**Vue.js.** Es una SPA que habla con el backend por HTTPS/REST + JWT. `HANDOFF.md` no fija versión de Vue, gestor de estado, kit de UI ni build tool — esas quedan abiertas para decidir al arrancar este repo (Vite es el build tool estándar actual para Vue, aunque no está explícito en el documento).

## Dónde está el backend

```
C:\Users\andre\OneDrive\Documentos\GitHub\sad-ucb-backend
```

**Antes de empezar a trabajar, lee estos dos archivos completos** (son la memoria del proyecto backend entre sesiones, no algo opcional):

- `C:\Users\andre\OneDrive\Documentos\GitHub\sad-ucb-backend\HANDOFF.md` — dominio completo: modelo de datos, reglas de negocio, máquina de estados de fases, RBAC, contrato de integración con IA, decisiones ya cerradas (marcadas `[RESUELTO]`/`[ACTUALIZACIÓN]`)
- `C:\Users\andre\OneDrive\Documentos\GitHub\sad-ucb-backend\NEXT_STEPS.md` — qué está implementado ahora mismo, qué falta, decisiones tomadas sesión por sesión con su motivo. **Revisa la sección "Estado actual" al principio del archivo cada vez que retomes trabajo** — cambia con cada sesión del lado del backend.

No asumas nada del backend sin haber leído estos dos archivos primero — evita repetir decisiones de diseño que ya se tomaron y quedaron documentadas ahí, o construir contra un contrato de API que no es el real.

## Cómo levantar el backend en local

```bash
cd C:\Users\andre\OneDrive\Documentos\GitHub\sad-ucb-backend
docker compose up -d                                    # Postgres 18 + pgvector
mvn spring-boot:run -Dspring-boot.run.profiles=dev       # arranca en :8080
```

Confirmar que levantó: `GET http://localhost:8080/actuator/health` → `{"status":"UP"}`.

Usuario ADMINISTRADOR de arranque (solo perfil `dev`, sembrado automático si no hay ninguno): `admin@ucb.edu.bo` / `admin123`.

## Contrato de la API

- **Base URL local:** `http://localhost:8080`
- **Documentación viva** (fuente de verdad real, generada del código — más confiable que cualquier resumen escrito a mano): `http://localhost:8080/swagger-ui.html` (interactiva) o `http://localhost:8080/v3/api-docs` (OpenAPI JSON crudo, para generar un cliente tipado si hace falta) Solo en el perfil `dev`: fuera de él están apagados a propósito y responden 404.
- **Auth** (`/api/v1/auth`, sin token): `POST /register`, `POST /login`, `POST /refresh`, `POST /logout`, `GET /me` (con token)
- **Todo el resto de endpoints** requiere header `Authorization: Bearer <accessToken>`
- **Vida de los tokens:** access token 30 min, refresh token 7 días, con **rotación** — cada llamada a `/refresh` invalida el refresh token usado y devuelve uno nuevo (no reusar un refresh token ya canjeado, falla) El **logout revoca el par completo** desde el 2026-09-21 (access + el refresh de ese mismo par), sin que el cliente tenga que mandar nada: cierra la sesión de ese dispositivo, no las de los demás.
- **Errores:** siempre `ProblemDetail` (RFC 7807) — `{"status": ..., "title": "...", "detail": "..."}`, nunca un formato de error propio o inconsistente entre endpoints
- **Subidas de archivo:** `multipart/form-data` (nunca JSON con base64)
- **Descargas de archivo** (evidencias, diccionario, borrador del MPA): requieren el header `Authorization`, así que **no se pueden usar como `<a href="...">` directo** — el navegador no manda el header en un link simple. Hay que hacer `fetch`/`axios` con el header, recibir la respuesta como `Blob`, y disparar la descarga desde ahí (`URL.createObjectURL` + link invisible clickeado programáticamente, o el equivalente del framework que uses)
- **CORS:** ya configurado en el backend, permite por defecto `http://localhost:5173`, `http://localhost:3000` y `http://localhost:4200` (Vite/CRA/Angular). Si tu servidor de desarrollo corre en otro puerto, hay que agregarlo a la variable de entorno `SAD_UCB_CORS_ALLOWED_ORIGINS` del backend (o correr el frontend en uno de esos tres puertos, más simple)

## Forma general del dominio (resumen — el detalle real está en HANDOFF.md)

- Un **proyecto** de auditoría tiene 11 sub-fases fijas, agrupadas en 5 fases padre (conocimiento de la entidad → alcance y objetivos → control interno → riesgos y materialidad → elaboración del MPA). El catálogo exacto (códigos, nombres, orden) está en `FaseCatalogo.java` del backend.
- Cada sub-fase tiene su propio estado: `NULL`/`OBSERVADO` → `PREPARADO` → `APROBADO` (terminal, sin vuelta atrás). Un operativo la prepara, un revisor la aprueba o la observa (con comentario obligatorio). Desde el 2026-09-22 el operativo también puede **retirarla de revisión** (`POST /fases/{id}/retirar`) mientras esté `PREPARADO`, para deshacer un "preparar" por error: vuelve a `OBSERVADO` si venía de una observación, o a `NULL` si no.
- Roles a nivel proyecto: `GERENTE`, `SUPERVISOR`, `SENIOR`, `JUNIOR` (los dos primeros son "revisores", los otros dos "operativos" — la distinción exacta está en `RolProyecto` del backend). A nivel sistema: `ADMINISTRADOR`/`USUARIO`.
- El `ADMINISTRADOR` gestiona usuarios, el diccionario y la bitácora del sistema, y **ve** todos los proyectos, pero **no escribe** en los que no es miembro: desde el 2026-09-20 su pase libre vale solo para peticiones GET (403 en preparar, aprobar, editar contenido, subir evidencias o tocar el equipo). La única excepción es borrar un proyecto. Hay separación de funciones a propósito — el detalle y el motivo están en `HANDOFF.md` §5.
- **Contraseña temporal** (2026-09-20). No hay ni puede haber "olvidé mi contraseña" mientras no haya correo, así que un `ADMINISTRADOR` restablece la de otra persona (`POST /usuarios/{id}/resetear-password`): el backend genera una al azar, la devuelve **en claro una sola vez** para que se la entregue a mano, y marca la cuenta. Mientras esa marca esté puesta, **toda la API le responde 403** salvo `GET /auth/me`, `POST /auth/cambiar-password` y `POST /auth/logout`. Afecta a cualquier pantalla, no solo a la de usuarios: ese 403 llega con `title: "Contraseña temporal"` y **no** hay que confundirlo con el de permisos ni tratarlo como sesión inválida — la sesión es válida, y cerrarla expulsaría a quien está haciendo lo correcto. `GET /auth/me` trae `passwordTemporal: boolean`.
- Según la sub-fase, el contenido es un formulario propio, una subida de archivos genérica (`evidencia`), o ambos.
- **Lo que todavía NO existe en el backend** (para no asumir que sí): ningún endpoint de IA (sugerencias de riesgos, candidatos de muestreo — están diseñados en `HANDOFF.md` §7 pero no implementados, bloqueado por el método de pago de Gemini), y el backend todavía no está desplegado a ningún entorno real (todo es local, Cloud Run pendiente de que exista la cuenta de GCP).

## Convenciones a mantener del lado del frontend

- El backend está en español (nombres de campos, mensajes de error) — mantené esa consistencia en el frontend en vez de mezclar idiomas en la UI/nombres de variables que reflejen el dominio.
- Cuando algo del contrato de la API no esté claro, confirmalo contra `/v3/api-docs` o preguntá — no lo inventes ni asumas un shape distinto al real.
