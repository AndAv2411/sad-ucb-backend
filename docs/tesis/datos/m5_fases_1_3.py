"""Módulo 5 — Contenido de las fases 1 a 3 y papeles de trabajo."""

_PRE_FORM = "El usuario es miembro del proyecto y la sub-fase no está aprobada."

CASOS = [
    dict(
        id="entorno-externo",
        nombre="Registrar el entorno externo (1.1)",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Documentar el entorno económico, el marco regulatorio y el marco normativo de la entidad auditada, "
                  "junto con sus objetivos y estrategias de negocio.",
        resumen=(
            "El miembro completa el formulario de la sub-fase 1.1 con la lista de competidores. El sistema lo guarda "
            "completo y lo deja disponible para el borrador del MPA."
        ),
        rf=[], hu=["HU-08"], figuras=["21"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 1.1 Entorno externo."),
            ("S", "El sistema muestra el formulario con Sector económico, Marco regulatorio, Marco normativo, Factores "
                  "económicos actuales, Objetivos, estrategias y riesgos del negocio, y la lista «Competidores», con los "
                  "datos guardados previamente y un texto de ayuda que distingue el marco regulatorio —las leyes y entes "
                  "que rigen a la entidad— del marco normativo —las normas contables y de auditoría aplicables— "
                  "(Figura 21)."),
            ("A", "El miembro completa los campos y agrega los competidores con «Agregar», indicando la razón social de "
                  "cada uno."),
            ("A", "El miembro presiona «Guardar»."),
            ("S", "El sistema guarda el formulario, reemplaza la lista de competidores por la enviada y muestra «Guardado. "
                  "Se guardó el entorno externo.»."),
        ],
        alternos=[
            ("3a", "Un competidor no tiene razón social: «La razón social del competidor es obligatoria». Regresa al "
                   "paso 3."),
            ("3b", "El miembro quita un competidor con la X de su fila; el cambio se aplica al guardar."),
            ("5a", "Otra persona guardó la sub-fase al mismo tiempo: FA-5."),
            ("2a", "La sub-fase está aprobada: el formulario se muestra en solo lectura (FA-6)."),
        ],
        postcondiciones=["El entorno externo queda registrado y disponible para el borrador del MPA "
                         "({cu:mpa-borrador}): el marco regulatorio y el marco normativo llenan el numeral 10 «Normas y "
                         "disposiciones legales aplicables»."],
        endpoints=["GET /api/v1/fases/{id}/entorno-externo", "PUT /api/v1/fases/{id}/entorno-externo"],
    ),
    dict(
        id="naturaleza",
        nombre="Registrar la naturaleza de la entidad (1.2)",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Documentar la actividad principal, la estructura de propiedad y los principales clientes de la "
                  "entidad.",
        resumen="El miembro completa el formulario de la sub-fase 1.2 y, si corresponde, adjunta el análisis de riesgo "
                "preliminar.",
        rf=[], hu=["HU-08"], figuras=["22"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 1.2 Naturaleza de la entidad."),
            ("S", "El sistema muestra el formulario con Actividad principal, Estructura de propiedad y Principales "
                  "clientes, junto con los bloques de archivos «Análisis de riesgo» y «Documentos de respaldo» "
                  "(Figura 22)."),
            ("A", "El miembro completa los campos y presiona «Guardar»."),
            ("S", "El sistema guarda el formulario y muestra «Guardado»."),
        ],
        alternos=[
            ("3a", "El miembro adjunta archivos en los bloques de la sub-fase ({cu:gestionar-archivos})."),
            ("4a", "Otra persona guardó la sub-fase al mismo tiempo: FA-5."),
            ("2a", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=["La naturaleza de la entidad queda registrada y disponible para el borrador del MPA."],
        endpoints=["GET /api/v1/fases/{id}/naturaleza-entidad", "PUT /api/v1/fases/{id}/naturaleza-entidad"],
    ),
    dict(
        id="alcance",
        nombre="Registrar alcance y objetivos (2.1)",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Definir el objetivo, el alcance del trabajo y el equipo del encargo.",
        resumen=(
            "El miembro registra el objetivo principal, los objetivos específicos, el alcance y los integrantes del "
            "equipo del encargo, que puede traer desde el equipo del proyecto."
        ),
        rf=["RF-05"], hu=["HU-03", "HU-09"], figuras=["23"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 2.1 Alcance y objetivos."),
            ("S", "El sistema muestra el formulario con Objetivo principal, Objetivos específicos, Alcance del trabajo y "
                  "la tabla «Equipo del encargo» con nombre, cargo y responsabilidad (Figura 23)."),
            ("A", "El miembro completa los objetivos y el alcance."),
            ("A", "El miembro presiona «Traer del equipo del proyecto»."),
            ("S", "El sistema agrega a la tabla los miembros del proyecto que todavía no figuran, con su rol como "
                  "cargo."),
            ("A", "El miembro completa las responsabilidades, agrega otros integrantes con «Agregar integrante» si hace "
                  "falta y presiona «Guardar»."),
            ("S", "El sistema guarda el formulario, reemplaza la lista de integrantes por la enviada y muestra "
                  "«Guardado»."),
        ],
        alternos=[
            ("5a", "Todos los miembros ya están en la tabla: «Sin cambios. El equipo del proyecto ya está en la "
                   "lista.»."),
            ("6a", "Un integrante no tiene nombre: «El nombre del integrante es obligatorio». Regresa al paso 6."),
            ("7a", "Otra persona guardó la sub-fase al mismo tiempo: FA-5."),
            ("2a", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=["El alcance, los objetivos y el equipo del encargo quedan registrados y disponibles para el "
                         "borrador del MPA."],
        nota="El equipo del encargo describe al equipo en el papel de trabajo; no otorga permisos en el sistema, que "
             "dependen del rol de cada persona en el proyecto.",
        endpoints=["GET /api/v1/fases/{id}/alcance-objetivo", "PUT /api/v1/fases/{id}/alcance-objetivo"],
    ),
    dict(
        id="tiempo-recursos",
        nombre="Registrar tiempo y recursos (2.2)",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Planificar el presupuesto, el cronograma, las sucursales a visitar y los entregables del encargo.",
        resumen="El miembro registra presupuesto, fechas clave, sucursales y entregables comprometidos. El sistema valida "
                "el orden de las fechas y guarda el formulario completo.",
        rf=["RF-05"], hu=[], figuras=["24"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 2.2 Tiempo y recursos."),
            ("S", "El sistema muestra el formulario con Presupuesto y Moneda, las fechas de inicio y fin de la auditoría "
                  "y del trabajo de campo, la fecha de la reunión de cierre con la gerencia, la lista «Sucursales a "
                  "visitar» y los «Entregables comprometidos»: Dictamen, Carta de control interno e Informe fiscal "
                  "(Figura 24)."),
            ("A", "El miembro completa los datos, agrega las sucursales, marca los entregables y presiona «Guardar»."),
            ("S", "El sistema valida las fechas, guarda el formulario y muestra «Guardado»."),
        ],
        alternos=[
            ("3a", "Una sucursal no tiene nombre: «El nombre de la sucursal es obligatorio». Regresa al paso 3."),
            ("4a", "Las fechas están invertidas: «La fecha de fin no puede ser anterior a la de inicio» o «El fin del "
                   "trabajo de campo no puede ser anterior a su inicio». Regresa al paso 3."),
            ("4b", "Otra persona guardó la sub-fase al mismo tiempo: FA-5."),
            ("2a", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=["El presupuesto, el cronograma, las sucursales y los entregables quedan registrados y "
                         "disponibles para el borrador del MPA."],
        endpoints=["GET /api/v1/fases/{id}/tiempo-recurso", "PUT /api/v1/fases/{id}/tiempo-recurso"],
    ),
    dict(
        id="crear-ciclo",
        nombre="Crear un ciclo de auditoría",
        actores=["Miembro del proyecto"],
        tipo="Secundario",
        proposito="Definir los ciclos de negocio (Ventas, Compras, Nómina…) con los que se agrupan y emparejan los "
                  "cuestionarios y los flujogramas.",
        resumen="Desde la sub-fase 3.1 o 3.2, el miembro crea un ciclo en el catálogo del proyecto, compartido por ambas "
                "sub-fases.",
        rf=["RF-06"], hu=[], figuras=["25", "26"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "En la sub-fase 3.1 o 3.2, el miembro presiona «Nuevo ciclo»."),
            ("S", "El sistema muestra un diálogo con Nombre (obligatorio) y Descripción."),
            ("A", "El miembro escribe el nombre del ciclo y, si lo desea, su descripción, y confirma."),
            ("S", "El sistema crea el ciclo en el catálogo del proyecto, muestra «Ciclo creado» y lo agrega a la "
                  "pantalla, listo para recibir su archivo."),
        ],
        alternos=[
            ("3a", "El nombre está vacío: «Escribe un nombre para el ciclo.». Regresa al paso 3."),
            ("4a", "Ya existe un ciclo con ese nombre en el proyecto: el sistema lo informa («Ciclo de auditoría "
                   "duplicado») y no lo crea."),
            ("5a", "Renombrar: el miembro presiona «Renombrar», cambia el nombre o la descripción y guarda."),
            ("5b", "Eliminar: el miembro presiona «Eliminar ciclo» y confirma; el sistema elimina el ciclo del "
                   "catálogo del proyecto. Los archivos no se borran: quedan sin ciclo y dejan de emparejarse."),
        ],
        postcondiciones=["El ciclo queda disponible en las sub-fases 3.1 y 3.2, que comparten el catálogo."],
        endpoints=["GET /api/v1/proyectos/{id}/ciclos", "POST /api/v1/proyectos/{id}/ciclos",
                   "PUT /api/v1/ciclos/{id}", "DELETE /api/v1/ciclos/{id}"],
    ),
    dict(
        id="subir-ci",
        nombre="Subir cuestionarios de control interno y flujogramas por ciclo (3.1 y 3.2)",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Documentar la evaluación del control interno con los cuestionarios y flujogramas elaborados por el "
                  "equipo, asociados a su ciclo de negocio.",
        resumen=(
            "La sub-fase 3.1 (cuestionarios) o 3.2 (flujogramas) se organiza por ciclo de negocio: el miembro sube el "
            "archivo desde el ciclo al que pertenece. El sistema lo registra como papel de trabajo de ese ciclo y "
            "muestra si el cuestionario y el flujograma del ciclo ya están los dos."
        ),
        rf=["RF-06", "RF-07"], hu=["HU-10"], figuras=["25", "26"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 3.1 Cuestionarios de control interno (o 3.2 Flujogramas)."),
            ("S", "El sistema muestra un bloque por cada ciclo del proyecto, con sus archivos (nombre, autor y fecha), "
                  "lo que hay del mismo ciclo en la otra sub-fase y su estado: «Completo» o «Falta el flujograma» "
                  "(Figura 25 o Figura 26)."),
            ("A", "En el bloque del ciclo que corresponde, el miembro presiona «Subir cuestionario» (o «Subir "
                  "flujograma») y selecciona el archivo."),
            ("S", "El sistema valida el tamaño (hasta 25 MB) y el formato (PDF, imagen, Word o Excel), almacena el archivo "
                  "asociado a la sub-fase, al ciclo y al tipo de papel de trabajo, registra autor y fecha, y muestra "
                  "«Archivo cargado. Se subió X.»."),
        ],
        alternos=[
            ("2c", "Todavía no hay ciclos: el sistema explica qué es un ciclo y ofrece crear el primero "
                   "({cu:crear-ciclo})."),
            ("3a", "El ciclo todavía no existe: el miembro lo crea ({cu:crear-ciclo})."),
            ("3b", "Hay archivos subidos sin ciclo (de antes de este diseño): se listan aparte, con el aviso de que no "
                   "se emparejan; para emparejarlos hay que volver a subirlos dentro de un ciclo."),
            ("4a", "El archivo supera el tamaño máximo: «El archivo pesa X. El máximo es 25 MB.». Regresa al paso 3."),
            ("4b", "El formato no está permitido: «Formato no permitido. Se aceptan PDF, imágenes, Word y Excel.». "
                   "Regresa al paso 3."),
            ("2a", "La sub-fase está aprobada: solo se pueden descargar archivos (FA-6)."),
            ("2b", "El miembro descarga o elimina un archivo ({cu:gestionar-archivos})."),
        ],
        postcondiciones=[
            "El cuestionario o flujograma queda registrado como papel de trabajo del ciclo.",
            "El borrador del MPA lo lista en su anexo de control interno.",
        ],
        endpoints=["POST /api/v1/evidencias", "GET /api/v1/proyectos/{id}/evidencias"],
    ),
    dict(
        id="gestionar-archivos",
        nombre="Gestionar los archivos de una sub-fase",
        actores=["Miembro del proyecto"],
        tipo="Primario",
        proposito="Respaldar el trabajo de cualquier sub-fase con documentos, y descargarlos o eliminarlos.",
        resumen=(
            "Cada sub-fase tiene el bloque «Documentos de respaldo» y, según corresponda, un bloque propio: análisis de "
            "riesgo (1.2 y 4.3), estados financieros (4.1) o programas de auditoría (5.1). El miembro sube, descarga o "
            "elimina archivos en esos bloques."
        ),
        rf=["RF-05", "RF-07"], hu=["HU-08"], figuras=["21", "29", "30"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "En una sub-fase, el miembro ubica el bloque de archivos correspondiente."),
            ("S", "El sistema muestra los archivos del bloque con nombre, autor y fecha."),
            ("A", "El miembro presiona «Subir archivo» y selecciona el archivo."),
            ("S", "El sistema valida el tamaño y el formato, almacena el archivo con el tipo del bloque y muestra "
                  "«Archivo cargado»."),
            ("A", "El miembro presiona «Descargar» en un archivo."),
            ("S", "El sistema entrega el archivo."),
        ],
        alternos=[
            ("1a", "La sub-fase está aprobada: solo se permite descargar («La fase está aprobada: no se pueden agregar ni "
                   "eliminar archivos.»)."),
            ("2a", "El bloque está vacío: «Todavía no se subió ningún archivo»."),
            ("4a", "El archivo supera los 25 MB o tiene un formato no permitido: el sistema lo rechaza con el mensaje "
                   "correspondiente. Regresa al paso 3."),
            ("5a", "Eliminar: el miembro presiona «Eliminar» y confirma «¿Eliminar \"X\"? No se puede deshacer.». El "
                   "sistema elimina el archivo y su registro."),
        ],
        postcondiciones=["Los archivos quedan registrados, o eliminados, como evidencia del proyecto."],
        nota="En la sub-fase 5.1 Programas de auditoría, el bloque principal es el de programas de auditoría: la "
             "sub-fase consiste en la subida de esos documentos.",
        endpoints=["POST /api/v1/evidencias", "GET /api/v1/proyectos/{id}/evidencias",
                   "GET /api/v1/evidencias/{id}/download", "DELETE /api/v1/evidencias/{id}"],
    ),
]
