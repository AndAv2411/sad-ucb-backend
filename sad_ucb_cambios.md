# SAD-UCB — Diseño final de base de datos
## Explicación de cambios respecto al diseño anterior (24 tablas → 28 tablas)

Este documento resume los cambios aplicados tras contrastar el diseño de base de datos aprobado en la defensa del primer semestre contra los 32 mockups aprobados por el director de Contaduría, más los 5 cambios solicitados en la reunión reciente.

**Metodología:** se revisó cada una de las pantallas del maquetado, se identificó cada campo/control mostrado, y se comparó contra las 24 tablas existentes. El resultado es un diseño de **28 tablas**: las 24 originales (algunas con columnas nuevas) más 4 tablas hijas nuevas para listas repetibles que los mockups revelaron.

---

## 1. Decisión estructural: modelo de estados de fase (confirmado contigo)

Este era tu punto abierto. Los mockups mostraban 3 representaciones distintas del estado (dashboard: 4 valores de proyecto; vista de fase padre: "Por iniciar/En revisión/Aprobado"; checkboxes de sub-fase: "Preparado/Revisado"). Se resolvió así:

- `fase.estado` es un **enum nullable** con exactamente 3 valores válidos: `PREPARADO`, `APROBADO`, `OBSERVADO` (cumple literalmente "solo 3 estados").
- **`NULL` = "Por iniciar"** — no es un cuarto valor del enum, es la ausencia de estado. Una fase recién creada nace con `estado = NULL`.
- La UI muestra `PREPARADO` como **"En revisión"** desde la perspectiva del revisor (el operativo ya la marcó lista).
- Rechazar (`OBSERVADO`) requiere `comentario_observacion` — queda registrado también en `fase_historial` para el rollback.
- `proyecto.estado` es un campo **separado y agregado** (`POR_INICIAR/EN_PROCESO/EN_REVISION/TERMINADO`), actualizado por el servicio de Flujo de Trabajo cuando cambian los estados de las fases del proyecto. No se deriva en cada consulta por rendimiento del dashboard.

Validado funcionalmente contra PostgreSQL: una fase nueva sin `UPDATE` muestra `estado = NULL` correctamente, y el CHECK constraint rechaza cualquier valor fuera de los 3 permitidos.

## 2. Los 5 cambios solicitados en la reunión

| # | Cambio pedido | Cómo se aplicó |
|---|---|---|
| 1 | Subir Programas de Auditoría además del MPA | No requiere tabla nueva. Nuevo valor `'programa_auditoria'` en `evidencia.contexto`, vinculado a la fase `'5'` |
| 2 | Reducir estados de fase a 3 | Resuelto en la sección 1 (enum nullable de 3 valores) |
| 3 | Naturaleza de la entidad: subir Análisis de Riesgo | No requiere columna nueva en `naturaleza_entidad`. Nuevo valor `'analisis_riesgo'` en `evidencia.contexto`, vinculado a la fase `'1.2'` |
| 4 | Alcance y objetivos: un solo texto en vez de lista | `alcance_objetivo.alcance_trabajo` (TEXT único) reemplaza la antigua lista de alcances múltiples |
| 5 | Evaluación de riesgos → mapa de calor | No requiere tabla nueva. El mapa de calor se calcula en consulta a partir de `riesgo.impacto` × `riesgo.probabilidad`, ya presentes en el diseño original |

## 3. Cambio ya aprobado anteriormente: cuestionarios CI como archivo

Las pantallas "Cuestionarios de control interno" y "Gestión de preguntas CI" del mockup (ítems 4.4.2.16 a 4.4.2.18) **se ignoraron**, tal como acordamos: no se implementan como formulario interactivo. Las fases 3.1 (Cuestionarios CI) y 3.2 (Flujogramas) ahora se resuelven únicamente con `fase` + `evidencia` (subida de archivo), sin tabla propia. Esto simplifica el diseño respecto a lo que se había planeado inicialmente para ese módulo.

## 4. Tablas nuevas (4) — listas repetibles detectadas en los mockups

Estas listas no estaban modeladas explícitamente en el diseño de 24 tablas:

- **`entorno_externo_competidor`**: la pantalla "Entorno externo" (1.1) tiene una tabla dinámica de "Principales competidores" (razón social) — se modeló como tabla hija en vez de array/JSON para mantener el estilo normalizado ya usado en `muestreo_elemento`.
- **`tiempo_recurso_sucursal`**: "Tiempo y recursos" (2.2) tiene una lista dinámica de sucursales a visitar.
- **`tiempo_recurso_entregable`**: "Entregables finales" es una selección múltiple de un catálogo fijo (Dictamen, Carta de control interno, Informe fiscal) — tabla de unión con `CHECK` en vez de columnas booleanas sueltas, por si se agregan tipos en el futuro.
- **`poblacion_elemento`**: la pantalla de "Carga de población" (4.2.1) sube un Excel de ~247 registros, los previsualiza y marca candidatos sugeridos por IA. Esto es **distinto** de `muestreo_elemento`, que ahora guarda únicamente la muestra final confirmada (ej. 3 elementos: 1 partida específica + 2 aleatorios). Sin esta separación, se perdería el detalle de la población completa y de qué candidatos sugirió la IA vs. cuáles confirmó el usuario.

## 5. Columnas nuevas en tablas existentes (por módulo)

**`usuario`**: `rol_sistema` (`ADMINISTRADOR`/`USUARIO`) — la pantalla "Gestión de usuarios" confirma un rol a nivel sistema, distinto del RBAC dinámico por proyecto.

**`proyecto`**: `razon_social`, `fecha_inicio`, `fecha_fin`, `horas_presupuestadas`, `moneda`, `estado` — todos pedidos en el formulario "Nuevo proyecto" y la vista de lista/dashboard.

**`proyecto_miembro`**: sin cambios de columnas. Se confirmó que el bucket "Revisores" del formulario es una simplificación de UI (al agregar cada persona se elige Gerente o Supervisor); el enum de 4 roles (`GERENTE`, `SUPERVISOR`, `SENIOR`, `JUNIOR`) se mantiene sin cambios.

**`naturaleza_entidad`**: `actividad_principal`, `estructura_propiedad`, `principales_clientes`.

**`alcance_objetivo`**: `objetivo_principal`, `objetivos_especificos`, `alcance_trabajo` (cambio #4).

**`tiempo_recurso`**: `presupuesto`, `moneda`, `fecha_inicio`, `fecha_fin`, `fecha_trabajo_campo_inicio`, `fecha_trabajo_campo_fin`, `fecha_reunion_cierre_gerencia`.

**`materialidad`**: rediseño casi completo — `empresa_pie`, `punto_referencia`, `valor_base`, `rango_pie_min/max`, `porcentaje_seleccionado`, `materialidad_criterio_min/max` (el slider "No material ↔ Muy material"), `valor_calculado`, `valor_redondeado`. La pantalla de cálculo de materialidad resultó ser la más detallada de todo el maquetado.

**`riesgo`**: `descripcion`, `categoria`, `manejo_riesgo`, `estrategia_control`, `comentarios`. Se mantienen `impacto`, `probabilidad`, `puntuacion` (ahora columna generada `impacto × probabilidad` en la versión PostgreSQL nativa), `sugerido_por_ia`, `referencia_nia`.

**`muestreo`**: ampliación importante — `poblacion_nombre`, `total_registros_poblacion`, `total_monto_poblacion`, `valor_monetario_poblacion`, `materialidad_ejecucion`, `factor_confianza`, `justificacion_factor_confianza`, `desviaciones_esperadas`, `riesgo_incorreccion_material`, `reduccion_riesgo_pruebas_controles`, `reduccion_riesgo_otros_procedimientos`, `intervalo_muestreo_calculado`, `tamano_muestra`. La pantalla "Configuración de muestreo" (4.2.2) es la más rica en parámetros de todo el sistema.

**`mpa`**: sin cambios de columnas (`bloqueado`, `fecha_bloqueo`). El botón "Revisión IA" visto en el mockup se descartó a tu pedido — no se diseñó tabla ni lógica para él.

## 6. Sin cambios

`token_revocado`, `fase_historial`, `evidencia` (solo se amplió el `CHECK` de `contexto`), `equipo_encargo`, `hallazgo`, `diccionario_documento` (se confirmaron sus 3 categorías: Plantilla/Normativa/Video), `auditoria_log`, `notificacion`, `nia_fragmento`, `rag_consulta_log`, `evaluacion`.

## 7. Resumen numérico

| | Diseño anterior | Diseño final |
|---|---|---|
| Tablas | 24 | 28 |
| Tablas nuevas | — | `entorno_externo_competidor`, `tiempo_recurso_sucursal`, `tiempo_recurso_entregable`, `poblacion_elemento` |
| Módulos afectados con columnas nuevas | — | 1, 2, 4, 5, 6 |
| Módulos sin cambios | — | 3.1/3.2 (simplificado a evidencia), 7, 9, 10, 11, 12, 13 |

## 8. Validación técnica

Ambos scripts (`sad_ucb_postgresql.sql` y `sad_ucb_vertabelo.sql`) se ejecutaron contra un PostgreSQL real (16, sintaxis DDL compatible con 18) sin errores, creando las 28 tablas correctamente. Se probó funcionalmente:
- Inserción de una fase nueva → `estado` queda `NULL` (por iniciar) ✓
- Columna generada `riesgo.puntuacion` calcula automáticamente `impacto × probabilidad` (versión PostgreSQL) ✓
- El `CHECK` constraint de `fase.estado` rechaza valores fuera de `PREPARADO/APROBADO/OBSERVADO` ✓

## 9. Puntos a confirmar cuando avances con el diseño físico

- **Moneda**: se modeló como `VARCHAR(10)` con `CHECK IN ('BOB','USD')`. Si prevés más monedas, mejor usar un catálogo separado.
- **`punto_referencia`** (materialidad) y **`estructura_propiedad`** (naturaleza entidad): se dejaron como `VARCHAR` libre en vez de catálogo, dado que son listas cortas y estables (Utilidad antes de impuestos, Sociedad Anónima, etc.). Si el docente quiere gestionarlas dinámicamente, se pueden convertir a tablas catálogo sin romper el resto del diseño.
- **`equipo_encargo`** vs **`proyecto_miembro`**: son intencionalmente independientes — la primera es un roster descriptivo de la pantalla "Alcance y objetivos" (Nombre/Cargo/Responsabilidad, texto libre), la segunda es el RBAC real del sistema (usuario + rol con permisos). No se deben confundir ni fusionar.
