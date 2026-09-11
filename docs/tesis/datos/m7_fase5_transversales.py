"""Módulo 7 — Fase 5 (MPA) y funciones transversales."""

CASOS = [
    dict(
        id="mpa-borrador",
        nombre="Generar el borrador del MPA",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Obtener un borrador del Memorándum de Planificación de Auditoría que consolide lo registrado en las "
                  "fases anteriores.",
        resumen=(
            "El miembro descarga el borrador. El sistema lo genera en el momento, en formato Word, con los datos vigentes "
            "del proyecto, y marca como pendientes las secciones que todavía no tienen datos."
        ),
        rf=["RF-12"], hu=["HU-17"], figuras=["31"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "El miembro abre la sub-fase 5.2 Elaboración del MPA."),
            ("S", "El sistema muestra el estado del MPA («Sin versión final» o «Bloqueado»), el paso 1 «Descargar "
                  "borrador (.docx)», el paso 2 «Subir versión final» y la tabla de versiones subidas (Figura 31)."),
            ("A", "El miembro presiona «Descargar borrador (.docx)»."),
            ("S", "El sistema reúne los datos del proyecto: entorno externo y competidores (1.1), naturaleza de la entidad "
                  "(1.2), alcance, objetivos y equipo (2.1), presupuesto, sucursales y entregables (2.2), materialidad "
                  "(4.1), riesgos (4.3), y los cuestionarios de control interno, flujogramas por ciclo y análisis de "
                  "riesgo subidos."),
            ("S", "El sistema genera el documento sección por sección —antecedentes; objetivos y alcance; equipo de "
                  "trabajo; presupuesto e informes a emitir; materialidad; valoración de riesgos, con el anexo del mapa de "
                  "calor; control interno, con el anexo de flujogramas; secciones a completar y bloque de firmas—, con la "
                  "leyenda «(pendiente…)» donde faltan datos, y lo entrega como «mpa-borrador.docx»."),
            ("A", "El miembro guarda el archivo y completa en Word las secciones narrativas."),
        ],
        alternos=[
            ("4a", "Algunas sub-fases no tienen contenido: las secciones correspondientes quedan como pendientes; el "
                   "borrador puede generarse en cualquier momento y tantas veces como se necesite."),
        ],
        postcondiciones=[
            "El borrador descargado refleja los datos vigentes del proyecto.",
            "El sistema no modifica ni guarda nada: el borrador se genera en cada solicitud.",
        ],
        nota="Los flujogramas se listan como anexo con su nombre de archivo y su ciclo, para adjuntarlos al documento "
             "final; no se incrustan como imágenes.",
        endpoints=["GET /api/v1/fases/{id}/mpa", "GET /api/v1/fases/{id}/mpa/borrador"],
    ),
    dict(
        id="mpa-final",
        nombre="Subir la versión final del MPA",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Registrar el Memorándum de Planificación de Auditoría terminado para su revisión y cierre.",
        resumen=(
            "El miembro sube la versión final del MPA. El sistema la almacena y marca el MPA como bloqueado; al aprobar "
            "el revisor la sub-fase 5.2, la planificación queda formalmente cerrada."
        ),
        rf=["RF-12"], hu=["HU-18"], figuras=["31"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto y la sub-fase 5.2 no está aprobada."],
        normal=[
            ("A", "En el paso 2 de la sub-fase 5.2, el miembro presiona «Subir versión final» y selecciona el archivo."),
            ("S", "El sistema pide confirmación: «Se subirá \"X\" y el MPA quedará marcado como bloqueado.»."),
            ("A", "El miembro confirma."),
            ("S", "El sistema valida el tamaño y el formato, almacena el archivo como versión final del MPA, marca el MPA "
                  "como bloqueado con su fecha, muestra «Versión final» y lo agrega a la tabla de versiones."),
            ("A", "El equipo envía la sub-fase 5.2 a revisión ({cu:enviar-revision})."),
            ("S", "Cuando el revisor aprueba la sub-fase ({cu:revisar-fase}), el sistema bloquea sus archivos y la "
                  "planificación queda cerrada."),
        ],
        alternos=[
            ("1a", "Ya existe una versión final: el botón dice «Subir otra versión» y el sistema advierte que se agregará "
                   "«…como una versión más. La anterior no se borra sola…»."),
            ("4a", "El archivo supera los 25 MB o tiene un formato no permitido: el sistema lo rechaza. Regresa al "
                   "paso 1."),
            ("4b", "El miembro descarga o elimina una versión de la tabla ({cu:gestionar-archivos}); al eliminar, el "
                   "sistema aclara «El MPA sigue marcado como bloqueado.»."),
            ("1b", "La sub-fase ya está aprobada: «La sub-fase está aprobada: no se pueden subir ni borrar archivos.»."),
        ],
        postcondiciones=[
            "La versión final queda registrada y el MPA marcado como bloqueado.",
            "Al aprobarse la sub-fase 5.2, el documento queda inmutable en el sistema.",
        ],
        endpoints=["POST /api/v1/fases/{id}/mpa/final"],
    ),
    dict(
        id="hallazgos",
        nombre="Gestionar hallazgos",
        actores=["Miembro del proyecto"],
        tipo="Primario",
        proposito="Registrar en cualquier momento las observaciones relevantes de la auditoría con sus cinco "
                  "componentes.",
        resumen=(
            "Desde la página del proyecto, el miembro registra, edita o elimina hallazgos con condición, criterio, causa, "
            "efecto y recomendación. Los hallazgos no dependen del estado de las sub-fases."
        ),
        rf=["RF-04"], hu=["HU-16"], figuras=["17"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "En la página del proyecto, el miembro presiona «Nuevo hallazgo» en el panel «Hallazgos»."),
            ("S", "El sistema muestra el diálogo con los campos Condición, Criterio, Causa, Efecto y Recomendación."),
            ("A", "El miembro completa los campos y guarda."),
            ("S", "El sistema registra el hallazgo con su autor y su fecha, muestra «Se agregó el hallazgo.» y lo "
                  "presenta en la lista."),
        ],
        alternos=[
            ("2a", "No hay hallazgos registrados: «Todavía no se registró ningún hallazgo»."),
            ("3a", "Todos los campos están vacíos: «Llena al menos uno de los campos del hallazgo.». Regresa al paso 3."),
            ("4a", "Editar: el miembro presiona «Editar» en un hallazgo, modifica los campos y guarda; el sistema muestra "
                   "«Se guardó el hallazgo.»."),
            ("4b", "Eliminar: el miembro presiona «Eliminar» y confirma «¿Eliminar \"…\"? No se puede deshacer.»; el "
                   "sistema elimina el hallazgo."),
        ],
        postcondiciones=["El hallazgo queda registrado, modificado o eliminado en el proyecto."],
        endpoints=["GET /api/v1/proyectos/{id}/hallazgos", "POST /api/v1/proyectos/{id}/hallazgos",
                   "PUT /api/v1/hallazgos/{id}", "DELETE /api/v1/hallazgos/{id}"],
    ),
    dict(
        id="consultar-diccionario",
        nombre="Consultar el diccionario normativo",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Consultar normas, plantillas, guías y videos de referencia sin salir del sistema.",
        resumen="El usuario filtra y busca recursos; descarga documentos o reproduce videos.",
        rf=["RF-03", "RF-10"], hu=["HU-19"], figuras=["18"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario selecciona «Diccionario» en la barra de navegación."),
            ("S", "El sistema muestra los documentos y videos agrupados por sección, con el filtro Todo, Documentos o "
                  "Videos y la búsqueda por nombre o sección (Figura 18)."),
            ("A", "El usuario filtra o busca y elige un recurso."),
            ("S", "Si es un documento, el sistema lo entrega para su descarga con su nombre y su extensión originales; si "
                  "es un video, lo reproduce en la página (YouTube, Vimeo o Drive) o lo abre en una pestaña nueva."),
        ],
        alternos=[
            ("2a", "El diccionario está vacío: «El diccionario está vacío.»."),
            ("3a", "Ningún recurso coincide con la búsqueda: «No hay resultados para esa búsqueda.»."),
            ("4a", "El enlace del video no es válido: «Enlace inválido»."),
        ],
        postcondiciones=["No hay cambios en el sistema (consulta)."],
        endpoints=["GET /api/v1/diccionario", "GET /api/v1/diccionario/{id}/download"],
    ),
    dict(
        id="evaluar",
        nombre="Evaluar a los miembros del equipo",
        actores=["Revisor"],
        tipo="Primario",
        proposito="Registrar la calificación académica (de 0 a 100) de cada integrante del proyecto.",
        resumen=(
            "El revisor asigna o cambia la nota y el comentario de cada miembro. Solo los revisores pueden ver las notas "
            "del equipo."
        ),
        rf=[], hu=[], figuras=[],
        estado="Implementado",
        precondiciones=["El usuario es revisor (Gerente o Supervisor) del proyecto."],
        normal=[
            ("A", "En la página del proyecto, el revisor abre el panel «Evaluación del equipo»."),
            ("S", "El sistema muestra cada miembro con su rol, su nota («{nota} / 100» o «Sin nota»), el comentario, quién "
                  "evaluó y la fecha, junto con el avance «N de M evaluados»."),
            ("A", "El revisor presiona «Poner nota» (o «Cambiar») en un miembro."),
            ("S", "El sistema muestra el diálogo «Nota de {nombre}» con la nota y el comentario."),
            ("A", "El revisor escribe la nota y, si lo desea, un comentario, y guarda."),
            ("S", "El sistema valida la nota, la registra reemplazando la anterior y muestra «Nota registrada para "
                  "{nombre}.»."),
        ],
        alternos=[
            ("1a", "El usuario es operativo: el panel no se muestra y el sistema no le permite consultar las notas."),
            ("6a", "La nota está fuera de rango o tiene más de dos decimales: «La nota mínima es 0», «La nota máxima es "
                   "100» o «Como máximo dos decimales». Regresa al paso 5."),
        ],
        postcondiciones=["La nota del miembro queda registrada con su evaluador y su fecha."],
        nota="Este caso de uso no estaba en los requisitos originales: surgió de la necesidad de la cátedra de calificar "
             "dentro del sistema. Hoy el estudiante no ve su propia nota (ver anexo de trazabilidad).",
        endpoints=["GET /api/v1/proyectos/{id}/evaluaciones", "POST /api/v1/proyectos/{id}/evaluaciones"],
    ),
    dict(
        id="notificaciones",
        nombre="Consultar notificaciones",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Enterarse de los cambios de estado de las sub-fases y de las invitaciones recibidas.",
        resumen=(
            "El usuario abre sus notificaciones desde la campana de la barra de navegación; al seleccionar una, el sistema "
            "la marca como leída y abre la sub-fase o el proyecto al que se refiere."
        ),
        rf=[], hu=["HU-05", "HU-06"], figuras=["15"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario presiona la campana de la barra de navegación, que muestra la cantidad de notificaciones "
                  "sin leer."),
            ("S", "El sistema muestra las últimas notificaciones con el proyecto, el mensaje (resaltado si no está leída) "
                  "y la fecha y hora."),
            ("A", "El usuario selecciona una notificación."),
            ("S", "El sistema la marca como leída y abre la sub-fase o el proyecto correspondiente."),
        ],
        alternos=[
            ("1a", "El usuario accede desde la tarjeta «Notificaciones» del panel principal ({cu:panel})."),
            ("2a", "No hay notificaciones: «No tienes notificaciones»."),
            ("3a", "El usuario presiona «Marcar leída» sin abrir la notificación: el sistema solo la marca como leída."),
        ],
        postcondiciones=["Las notificaciones consultadas quedan marcadas como leídas."],
        nota="El sistema genera notificaciones cuando una sub-fase se envía a revisión (para los revisores), cuando se "
             "aprueba u observa (para los operativos) y cuando alguien recibe una invitación.",
        endpoints=["GET /api/v1/notificaciones", "PATCH /api/v1/notificaciones/{id}/leer"],
    ),
]
