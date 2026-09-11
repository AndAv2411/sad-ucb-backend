"""Versión general (resumida) para el documento de tesis: 15 casos de uso, todos con escenario, y 7 figuras.

Describe el sistema completo en presente (diseño final), sin marcas de estado de implementación.
Los códigos CU se asignan por orden de CASOS; en los textos se citan como {cu:id}.
"""

TITULO = "Escenarios de casos de uso y diagramas UML actualizados"
SUBTITULO = "Sistema de Auditoría Digital UCB (SAD-UCB)"

INTRO = [
    "Esta sección presenta los casos de uso del sistema SAD-UCB en rasgos generales y el escenario de cada uno. "
    "Cada escenario describe la interacción entre el actor y el sistema; en línea con la norma de presentación de "
    "trabajos de grado de la carrera, según la cual la interfaz es la respuesta del sistema a las interacciones del "
    "usuario, las respuestas del sistema remiten a las pantallas del maquetado (Figuras 13 a 34).",
    "Los escenarios siguen el formato expandido: el curso normal de los eventos se presenta en dos columnas —acción del "
    "actor y respuesta del sistema— y los cursos alternos se identifican con el paso en que se originan (por ejemplo, 3a "
    "es una alternativa al paso 3). En todos los casos el sistema verifica, en cada acción, los permisos del rol del "
    "usuario en el proyecto.",
    "Respecto de los requerimientos del documento, tres se atendieron con un enfoque distinto, acordado con la "
    "institución beneficiaria durante el desarrollo: los cuestionarios de control interno (RF-06) se elaboran fuera del "
    "sistema y se suben por ciclo de negocio, sin banco de preguntas; el MPA (RF-12) se genera como borrador en Word y "
    "la versión final se sube al sistema, en lugar de exportarse a PDF; y la aprobación de una sub-fase ya no "
    "desbloquea la siguiente. La asistencia de inteligencia artificial (RF-13) se integra en la evaluación de riesgos y "
    "en el muestreo, siempre sujeta a la confirmación del usuario.",
]

ACTORES_INTRO = (
    "El sistema combina un rol de sistema, que distingue al Superadministrador, con un rol por proyecto: una misma "
    "persona puede ser operativa en un proyecto y revisora en otro. La Tabla {t} resume los actores y su "
    "correspondencia con los del diseño inicial."
)

# (actor, descripción, equivalencia en el diseño inicial)
ACTORES = [
    ("Visitante", "Persona sin sesión iniciada; puede registrarse e iniciar sesión.", "—"),
    ("Usuario autenticado", "Cualquier cuenta activa con sesión iniciada; crea proyectos, responde invitaciones y "
                            "consulta el diccionario.", "Estudiante o Docente"),
    ("Superadministrador", "Gestiona las cuentas, el diccionario normativo y la base normativa de la IA; supervisa y "
                           "puede eliminar cualquier proyecto.", "Administrador académico"),
    ("Miembro del proyecto", "Revisor u operativo de un proyecto concreto; el rol se asigna por proyecto.",
     "Estudiante o Docente"),
    ("Revisor", "Gerente o Supervisor: aprueba u observa sub-fases, gestiona roles y califica al equipo. Suele ser el "
                "docente.", "Docente «Rol Superior»"),
    ("Operativo", "Senior o Junior: registra el contenido y envía las sub-fases a revisión.",
     "Estudiante «Rol Operativo»"),
    ("Servicio de IA", "Actor externo (RAG + Gemini) que solo sugiere; toda sugerencia requiere la confirmación del "
                       "usuario.", "API de Gemini «IA Externa»"),
]

# (hijo, padre, dirección en el diagrama). En un diagrama izquierda→derecha, «left» y «right» apilan a los actores en
# vertical: así, con smetana, las generalizaciones no cruzan las asociaciones con los casos de uso.
GENERALIZACIONES = [
    ("Superadministrador", "Usuario autenticado", "right"),
    ("Miembro del proyecto", "Usuario autenticado", "left"),
    ("Revisor", "Miembro del proyecto", "left"),
    ("Operativo", "Miembro del proyecto", "left"),
]

# Orden de declaración en el diagrama de casos de uso. Smetana acomoda cada columna a partir de este orden; el elegido
# agrupa los casos de uso de cada actor y deja la asistencia de IA a la derecha de los casos que extiende. El Servicio
# de IA no figura: se declara después del sistema, como actor secundario de la extensión.
ORDEN_ACTORES = ["Visitante", "Superadministrador", "Usuario autenticado", "Miembro del proyecto", "Revisor",
                 "Operativo"]
ORDEN_DIAGRAMA = ["cuentas", "supervisar", "base-normativa", "diccionario", "acceder", "proyectos", "contenido",
                  "materialidad", "riesgos", "muestreo", "mpa", "hallazgos", "revisar", "evaluar", "asistencia-ia"]

DIAGRAMA_INTRO = (
    "La Figura {f} presenta el diagrama de casos de uso actualizado. Revisor y Operativo especializan a Miembro del "
    "proyecto, que a su vez especializa a Usuario autenticado, al igual que el Superadministrador, quien concentra "
    "cuatro funciones propias: la gestión de las cuentas, del diccionario normativo y de la base normativa de la IA, y "
    "la supervisión de todos los proyectos. La asistencia de IA se modela como una extensión de la evaluación de "
    "riesgos y del muestreo."
)

ESCENARIOS_INTRO = (
    "A continuación se detallan los escenarios de los quince casos de uso, de {cu:acceder} a {cu:asistencia-ia}: el "
    "acceso, la administración de la plataforma, el flujo completo de la planificación, los registros del proyecto y la "
    "asistencia de IA, que incluye el enmascaramiento de los datos sensibles."
)

CASOS = [
    dict(
        id="acceder",
        nombre="Acceder al sistema",
        primarios=["Visitante", "Usuario autenticado"],
        referencias="RF-01 · HU-01 · Figuras 13, 14 y 28",
        proposito="Registrarse, iniciar y cerrar sesión de forma segura y administrar la propia contraseña.",
        precondicion="La persona tiene una cuenta activa, o un correo que todavía no está registrado.",
        normal=[
            ("A", "El visitante ingresa a la plataforma."),
            ("S", "Muestra la pantalla de inicio de sesión (Figura 13)."),
            ("A", "Ingresa su correo y su contraseña y presiona «Entrar»."),
            ("S", "Verifica las credenciales y el estado de la cuenta, inicia la sesión y muestra el panel principal "
                  "(Figura 15)."),
            ("A", "Al terminar, selecciona «Cerrar sesión» en el menú de su avatar y confirma."),
            ("S", "Revoca la sesión y vuelve a la pantalla de inicio de sesión."),
        ],
        alternos=[
            ("1a", "No tiene cuenta: se registra con nombre, correo y contraseña (Figura 14). El sistema valida la "
                   "política de contraseñas (8 a 72 caracteres, con letras y números), crea la cuenta con rol Usuario e "
                   "inicia la sesión."),
            ("4a", "Credenciales incorrectas o cuenta desactivada: «Email o contraseña incorrectos»."),
            ("4b", "La sesión vence durante el uso: el sistema la renueva de forma transparente o solicita volver a "
                   "iniciar sesión."),
            ("5a", "Cambiar la contraseña: desde «Perfil» (Figura 28) indica la actual y la nueva; el sistema la valida, "
                   "cierra las sesiones de los demás dispositivos y mantiene la actual."),
        ],
        postcondicion="El usuario accede solo a las funciones que corresponden a su rol.",
    ),
    dict(
        id="cuentas",
        nombre="Gestionar las cuentas de usuario",
        primarios=["Superadministrador"],
        referencias="RF-02 · HU-21 · Figuras 20 y 27",
        proposito="Controlar el acceso a la plataforma: crear, editar, desactivar y reactivar cuentas.",
        precondicion="Sesión iniciada como Superadministrador.",
        normal=[
            ("A", "Selecciona «Usuarios» en la barra de navegación (Figura 20)."),
            ("S", "Muestra la lista paginada de cuentas, con búsqueda por nombre o correo y filtro por estado "
                  "(Figura 27)."),
            ("A", "Presiona «Nuevo usuario» e ingresa el nombre, el correo, la contraseña inicial y el rol de sistema."),
            ("S", "Valida los datos y la política de contraseñas, crea la cuenta activa y confirma que la persona ya "
                  "puede iniciar sesión."),
            ("A", "Para modificar una cuenta, presiona «Editar», cambia sus datos o su rol y guarda."),
            ("S", "Valida y guarda los cambios."),
        ],
        alternos=[
            ("2a", "La búsqueda no encuentra coincidencias: «Ningún usuario coincide con la búsqueda»."),
            ("4a", "El correo ya está registrado o la contraseña no cumple la política: el sistema lo informa y no crea "
                   "la cuenta."),
            ("5a", "Desactivar una cuenta: previa confirmación, queda inactiva (borrado lógico) y sus sesiones se cierran; "
                   "«Reactivar» la habilita de nuevo."),
            ("6a", "Sobre su propia cuenta, el sistema impide que el Superadministrador se desactive o se quite el rol, "
                   "para no dejar la plataforma sin administrador."),
        ],
        postcondicion="Las cuentas quedan actualizadas y una cuenta inactiva no puede iniciar sesión; siempre existe al "
                      "menos un Superadministrador activo.",
    ),
    dict(
        id="diccionario",
        nombre="Gestionar el diccionario normativo",
        primarios=["Superadministrador", "Usuario autenticado"],
        referencias="RF-03, RF-10 · HU-19, HU-23 · Figura 18",
        proposito="Mantener y consultar el repositorio de normas, plantillas, guías y videos de referencia.",
        precondicion="Sesión iniciada; la gestión de recursos requiere el rol de Superadministrador.",
        normal=[
            ("A", "El Superadministrador selecciona «Diccionario» en la barra de navegación."),
            ("S", "Muestra los recursos agrupados por sección, con las opciones de gestión habilitadas para su rol "
                  "(Figura 18)."),
            ("A", "Presiona «Agregar» y carga un documento (PDF, Word o Excel) o el enlace de un video, con su nombre y "
                  "sección."),
            ("S", "Valida el tipo y el tamaño, almacena el recurso con su autor y fecha y lo publica para todos los "
                  "usuarios."),
        ],
        alternos=[
            ("1a", "Cualquier usuario autenticado consulta el diccionario: filtra por documentos o videos, busca por "
                   "nombre y descarga el documento o reproduce el video, sin opciones de gestión."),
            ("3a", "Formato no permitido o archivo mayor a 25 MB: el sistema rechaza la carga."),
            ("4a", "Eliminar un recurso: previa confirmación, deja de estar disponible para todos los usuarios."),
        ],
        postcondicion="El diccionario queda actualizado y disponible para todos los usuarios.",
    ),
    dict(
        id="supervisar",
        nombre="Supervisar y eliminar proyectos",
        primarios=["Superadministrador"],
        referencias="RF-02 · HU-04 · Figuras 17 y 19",
        proposito="Tener visibilidad de todos los encargos de la carrera y eliminar los que no correspondan.",
        precondicion="Sesión iniciada como Superadministrador.",
        normal=[
            ("A", "Selecciona «Proyectos» en la barra de navegación."),
            ("S", "Muestra todos los proyectos de la plataforma, no solo aquellos en los que participa, con búsqueda y "
                  "filtros por período académico y estado (Figura 19)."),
            ("A", "Abre un proyecto."),
            ("S", "Muestra la página del proyecto con su equipo, su avance y sus sub-fases (Figura 17); el "
                  "Superadministrador puede realizar cualquier acción del proyecto sin ser miembro."),
            ("A", "Presiona «Borrar proyecto» y confirma escribiendo el nombre del proyecto."),
            ("S", "Elimina el proyecto con todo su contenido, registra la acción en la bitácora de trazabilidad y vuelve "
                  "a la lista de proyectos."),
        ],
        alternos=[
            ("5a", "El proyecto tiene alguna sub-fase aprobada: el borrado está deshabilitado, porque es trabajo "
                   "terminado y calificado."),
            ("5b", "El nombre escrito no coincide: el botón de borrado permanece deshabilitado."),
        ],
        postcondicion="La lista de proyectos queda depurada y la eliminación, registrada en la bitácora.",
    ),
    dict(
        id="base-normativa",
        nombre="Gestionar la base normativa de la IA",
        primarios=["Superadministrador"],
        secundarios=["Servicio de IA"],
        referencias="RF-13 · RNF-06 · Figura 18",
        proposito="Elegir qué documentos del diccionario consulta la IA, para que recupere las normas por similitud "
                  "semántica al fundamentar sus sugerencias.",
        precondicion="Sesión iniciada como Superadministrador; el documento está en el diccionario en formato PDF o "
                     "Word.",
        normal=[
            ("A", "Presiona «Usar en la IA» en un documento del diccionario (Figura 18)."),
            ("S", "Envía el archivo al servicio de IA y muestra «Indexando…» mientras dura."),
            ("S", "El servicio de IA extrae el texto, lo divide en fragmentos, calcula su representación vectorial y los "
                  "almacena en la base vectorial (pgvector)."),
            ("S", "Marca el documento como parte de la base de la IA e informa cuántos fragmentos quedaron indexados."),
        ],
        alternos=[
            ("1a", "Quitar un documento de la base: el servicio de IA borra sus fragmentos y el documento sigue en el "
                   "diccionario."),
            ("2a", "El servicio de IA no está disponible: el sistema lo informa, el documento queda marcado con error y "
                   "se puede reintentar; el resto de la plataforma sigue operando con normalidad."),
            ("3a", "El documento no tiene texto extraíble (por ejemplo, un PDF escaneado): el sistema informa el motivo."),
        ],
        postcondicion="Las normas incorporadas quedan disponibles para fundamentar las sugerencias de riesgos y de "
                      "partidas específicas, y todos los usuarios ven qué documentos consulta la IA.",
    ),
    dict(
        id="proyectos",
        nombre="Gestionar proyectos y equipo",
        primarios=["Usuario autenticado"],
        referencias="RF-02 · HU-02, HU-04 · Figuras 15, 16, 17 y 19",
        proposito="Crear encargos de auditoría, conformar el equipo con roles por proyecto y acceder a ellos.",
        precondicion="Sesión iniciada; las personas que se invitarán tienen una cuenta.",
        normal=[
            ("A", "Presiona «Nuevo proyecto» desde el panel principal (Figura 15)."),
            ("S", "Muestra el formulario de datos generales y la sección para invitar al equipo (Figura 16)."),
            ("A", "Ingresa el nombre, la entidad auditada, las fechas, las horas, la moneda, el período académico y su "
                  "propio rol, e invita a otras personas por correo con un rol propuesto."),
            ("S", "Crea el proyecto con sus 11 sub-fases en estado «Por iniciar», lo registra como miembro, envía y "
                  "notifica las invitaciones y muestra la página del proyecto (Figura 17)."),
            ("A", "Cada invitado acepta la invitación desde su panel principal."),
            ("S", "Lo registra como miembro con el rol propuesto; el proyecto aparece en su lista (Figura 19)."),
        ],
        alternos=[
            ("3a", "Faltan datos obligatorios o las fechas están invertidas: mensajes de validación."),
            ("4a", "Un correo no tiene cuenta o ya fue invitado: el proyecto se crea igual y el sistema informa qué "
                   "invitaciones no se enviaron."),
            ("5a", "El invitado rechaza la invitación: no obtiene acceso al proyecto."),
            ("6a", "Un revisor cambia el rol de otro miembro: el sistema no permite cambiar el propio rol ni dejar el "
                   "proyecto sin revisores o sin operativos."),
        ],
        postcondicion="El proyecto solo es visible para sus miembros y el Superadministrador, con roles por proyecto.",
    ),
    dict(
        id="contenido",
        nombre="Registrar el contenido de las sub-fases",
        primarios=["Miembro del proyecto"],
        referencias="RF-05, RF-06, RF-07 · HU-03, HU-08, HU-09, HU-10 · Figuras 21 a 26",
        proposito="Documentar el conocimiento de la entidad, el alcance, el tiempo y los recursos, y los papeles de "
                  "trabajo de control interno y de programas de auditoría.",
        precondicion="El usuario es miembro del proyecto y la sub-fase no está aprobada.",
        normal=[
            ("A", "Abre una sub-fase desde el índice de fases del proyecto (Figura 17)."),
            ("S", "Muestra su estado y su contenido: un formulario (sub-fases 1.1 a 2.2, Figuras 21 a 24) o bloques de "
                  "archivos (3.1, 3.2 y 5.1, Figuras 25 y 26)."),
            ("A", "Completa el formulario, con sus listas (competidores, equipo del encargo, sucursales), y presiona "
                  "«Guardar»."),
            ("S", "Valida y guarda el contenido."),
            ("A", "En los bloques de archivos elige el ciclo de negocio (3.1 y 3.2) y sube el cuestionario, el flujograma "
                  "o el documento."),
            ("S", "Valida el tamaño (hasta 25 MB) y el formato (PDF, imagen, Word o Excel) y registra el archivo con su "
                  "autor y fecha."),
        ],
        alternos=[
            ("2a", "La sub-fase está aprobada: todo se muestra en solo lectura."),
            ("3a", "Datos inválidos, como fechas invertidas: mensaje junto al campo."),
            ("4a", "Otra persona guardó la misma sub-fase al mismo tiempo: el sistema no sobrescribe su trabajo y pide "
                   "recargar."),
            ("5a", "El ciclo no existe: el miembro lo crea con «Nuevo ciclo», y queda compartido entre 3.1 y 3.2."),
        ],
        postcondicion="El contenido queda registrado y disponible para el borrador del MPA.",
    ),
    dict(
        id="revisar",
        nombre="Revisar una sub-fase",
        primarios=["Operativo", "Revisor"],
        referencias="RF-11 · HU-05, HU-06, HU-07, HU-20 · Figura 21",
        proposito="Aplicar el control de calidad por sub-fase, como en una firma de auditoría.",
        precondicion="La sub-fase tiene contenido; el operativo y el revisor son miembros del proyecto.",
        normal=[
            ("A", "El operativo presiona «Marcar preparada» en el encabezado de la sub-fase (Figura 21)."),
            ("S", "Cambia el estado a En revisión, registra el historial y la bitácora de trazabilidad y notifica a los "
                  "revisores."),
            ("A", "El revisor abre la sub-fase desde la notificación, examina el contenido y presiona «Aprobar»."),
            ("S", "Cambia el estado a Aprobado (estado final), bloquea el contenido, notifica a los operativos y "
                  "actualiza el avance y el estado del proyecto."),
        ],
        alternos=[
            ("1a", "El usuario no tiene el rol requerido: la acción aparece deshabilitada."),
            ("3a", "Observar: el revisor escribe un comentario obligatorio; el sistema devuelve la sub-fase al estado "
                   "Observado, notifica al equipo y muestra la observación. El operativo corrige y vuelve al paso 1."),
            ("4a", "Otra persona cambió el estado mientras tanto: el sistema rechaza la transición."),
        ],
        postcondicion="Cada transición queda en el historial y en la bitácora de trazabilidad; una sub-fase aprobada no "
                      "puede modificarse.",
    ),
    dict(
        id="materialidad",
        nombre="Calcular la materialidad",
        primarios=["Miembro del proyecto"],
        referencias="RF-08 · HU-13 · Figura 29",
        proposito="Determinar la materialidad global y la de desempeño (NIA 320).",
        precondicion="El usuario es miembro del proyecto y la sub-fase 4.1 no está aprobada.",
        normal=[
            ("A", "Abre la sub-fase 4.1 Cálculo de materialidad."),
            ("S", "Muestra el formulario de materialidad global y de desempeño (Figura 29)."),
            ("A", "Indica si la entidad es de interés público, el punto de referencia, el valor base, el rango y el "
                  "porcentaje."),
            ("S", "Calcula en pantalla la materialidad y el rango de criterio."),
            ("A", "Ingresa el redondeo según su criterio profesional y el porcentaje de desempeño, y guarda."),
            ("S", "Calcula la materialidad de desempeño sobre la global redondeada y guarda el cálculo."),
        ],
        alternos=[
            ("3a", "Valores negativos o porcentajes mayores al 100 %: mensajes de validación."),
            ("5a", "El redondeo queda fuera del rango, o el porcentaje de desempeño fuera del 70 %–80 %: el sistema lo "
                   "advierte sin impedir el guardado."),
            ("5b", "Adjunta el Excel de estados financieros o del cálculo completo."),
        ],
        postcondicion="La materialidad queda disponible para el muestreo y el MPA.",
    ),
    dict(
        id="riesgos",
        nombre="Evaluar los riesgos",
        primarios=["Miembro del proyecto"],
        secundarios=["Servicio de IA"],
        referencias="RF-09, RF-13 · HU-11, HU-12 · Figura 30",
        proposito="Identificar y valorar los riesgos de auditoría en una matriz con mapa de calor.",
        precondicion="El usuario es miembro del proyecto y la sub-fase 4.3 no está aprobada.",
        normal=[
            ("A", "Abre la sub-fase 4.3 Evaluación de riesgos."),
            ("S", "Muestra la matriz de riesgos y el mapa de calor (Figura 30)."),
            ("A", "Agrega un riesgo con su descripción, categoría, manejo, impacto y probabilidad (de 1 a 5), estrategia "
                  "de control y referencia NIA."),
            ("S", "Calcula la puntuación (impacto × probabilidad) y actualiza la matriz y el mapa de calor."),
        ],
        alternos=[
            ("3a", "Edita o elimina un riesgo: el sistema recalcula la matriz y el mapa."),
            ("3b", "«Sugerencias IA»: el sistema enmascara los datos sensibles y consulta al servicio de IA, que recupera "
                   "las NIA pertinentes y consulta a Gemini. El miembro acepta, edita o descarta cada sugerencia; solo las "
                   "aceptadas se guardan, marcadas como sugeridas por IA (candado pedagógico)."),
            ("3c", "El servicio de IA no responde: el sistema lo informa y el miembro continúa manualmente."),
        ],
        postcondicion="La matriz y el mapa de calor quedan actualizados y alimentan el MPA.",
    ),
    dict(
        id="muestreo",
        nombre="Realizar el muestreo de auditoría",
        primarios=["Miembro del proyecto"],
        secundarios=["Servicio de IA"],
        referencias="RF-08, RF-13 · HU-14, HU-15 · Figuras 32 a 34",
        proposito="Seleccionar la muestra de auditoría por unidad monetaria.",
        precondicion="El usuario es miembro del proyecto, la sub-fase 4.2 no está aprobada y la materialidad está "
                     "calculada.",
        normal=[
            ("A", "Sube el Excel de la población."),
            ("S", "Muestra una vista previa para indicar la fila de cabecera y las columnas (Figura 32)."),
            ("A", "Confirma el mapeo de columnas e importa."),
            ("S", "Importa los registros, guarda el archivo como evidencia y muestra los totales y la tabla de elementos "
                  "(Figura 32b)."),
            ("A", "Marca las partidas específicas, completa la configuración (materialidad de ejecución, factor de "
                  "confianza, riesgo) y presiona «Ejecutar muestreo» (Figura 33)."),
            ("S", "Calcula el intervalo y el tamaño de la muestra, selecciona los elementos a partir de un inicio "
                  "aleatorio y muestra el resultado (Figura 34)."),
            ("A", "Revisa el resultado y presiona «Confirmar muestra»."),
        ],
        alternos=[
            ("3a", "Una fila tiene un saldo no numérico o no hay filas válidas: el sistema indica la fila del Excel."),
            ("5a", "«Candidatos IA»: la IA señala los saldos anómalos o muy grandes con su motivo, y el miembro decide "
                   "cuáles marca como partida específica."),
            ("5b", "Faltan datos de configuración: el sistema indica cuál."),
            ("7a", "«Volver a ejecutar»: nueva selección aleatoria; las partidas específicas se mantienen."),
        ],
        postcondicion="La muestra queda registrada con sus partidas específicas y sus elementos aleatorios.",
    ),
    dict(
        id="mpa",
        nombre="Elaborar el MPA",
        primarios=["Miembro del proyecto"],
        referencias="RF-12 · HU-17, HU-18 · Figura 31",
        proposito="Consolidar la planificación en el Memorándum de Planificación de Auditoría.",
        precondicion="El usuario es miembro del proyecto y la sub-fase 5.2 no está aprobada.",
        normal=[
            ("A", "Abre la sub-fase 5.2 y presiona «Descargar borrador (.docx)» (Figura 31)."),
            ("S", "Genera el borrador en Word con los datos de las fases anteriores, marca «(pendiente…)» donde faltan "
                  "datos y lo entrega."),
            ("A", "Completa el documento fuera del sistema y sube la versión final."),
            ("S", "Registra la versión final como evidencia y marca el MPA como bloqueado."),
            ("A", "El equipo envía la sub-fase 5.2 a revisión y el revisor la aprueba ({cu:revisar})."),
            ("S", "Da por cerrada la planificación; el documento queda inmutable."),
        ],
        alternos=[
            ("3a", "Sube otra versión: se agrega a la tabla de versiones."),
            ("5a", "El revisor observa el MPA: el equipo lo corrige y vuelve a subirlo."),
        ],
        postcondicion="El MPA final queda registrado y bloqueado como evidencia del encargo.",
    ),
    dict(
        id="hallazgos",
        nombre="Registrar hallazgos",
        primarios=["Miembro del proyecto"],
        referencias="RF-04 · HU-16 · Figura 17",
        proposito="Documentar en cualquier momento las observaciones relevantes de la auditoría con sus cinco "
                  "componentes.",
        precondicion="El usuario es miembro del proyecto; los hallazgos no dependen del estado de las sub-fases.",
        normal=[
            ("A", "En la página del proyecto, presiona «Nuevo hallazgo» en el panel «Hallazgos» (Figura 17)."),
            ("S", "Muestra el formulario con la condición, el criterio, la causa, el efecto y la recomendación."),
            ("A", "Completa los campos y guarda."),
            ("S", "Registra el hallazgo con su autor y su fecha y lo presenta en la lista del proyecto."),
        ],
        alternos=[
            ("2a", "No hay hallazgos registrados: «Todavía no se registró ningún hallazgo»."),
            ("3a", "Todos los campos están vacíos: «Llena al menos uno de los campos del hallazgo.»."),
            ("4a", "Editar un hallazgo: modifica sus campos y guarda."),
            ("4b", "Eliminar un hallazgo: previa confirmación, se elimina de forma definitiva."),
        ],
        postcondicion="El hallazgo queda registrado en el proyecto y disponible para el equipo.",
    ),
    dict(
        id="evaluar",
        nombre="Evaluar al equipo",
        primarios=["Revisor"],
        referencias="Requisito de la cátedra incorporado durante el desarrollo (sin figura en el maquetado)",
        proposito="Registrar la calificación académica, de 0 a 100, de cada integrante del proyecto.",
        precondicion="El usuario es revisor (Gerente o Supervisor) del proyecto.",
        normal=[
            ("A", "En la página del proyecto, abre el panel «Evaluación del equipo»."),
            ("S", "Muestra a cada miembro con su rol, su nota o «Sin nota», el comentario, quién lo evaluó y el avance "
                  "«N de M evaluados»."),
            ("A", "Presiona «Poner nota» (o «Cambiar») en un miembro, escribe la nota y, si lo desea, un comentario, y "
                  "guarda."),
            ("S", "Valida la nota, la registra con su evaluador y su fecha, reemplazando la anterior, y confirma el "
                  "registro."),
        ],
        alternos=[
            ("1a", "El usuario es operativo: el panel no se muestra y el sistema no le permite consultar las notas."),
            ("3a", "La nota está fuera del rango de 0 a 100 o tiene más de dos decimales: mensaje de validación."),
        ],
        postcondicion="La nota queda registrada con su evaluador y su fecha, visible solo para los revisores del "
                      "proyecto.",
    ),
    dict(
        id="asistencia-ia",
        nombre="Solicitar asistencia de IA",
        primarios=[],
        secundarios=["Servicio de IA"],
        extiende=["riesgos", "muestreo"],
        actores_texto="Miembro del proyecto, desde {cu:riesgos} o {cu:muestreo}; Servicio de IA (secundario)",
        referencias="RF-13 · RNF-06, RNF-07 · HU-11, HU-14 · Figuras 30 y 32b",
        proposito="Obtener sugerencias fundamentadas en las NIA —riesgos o candidatos a partidas específicas— sin "
                  "exponer datos sensibles y sin que la IA decida por el estudiante.",
        precondicion="El usuario está en la evaluación de riesgos (4.3) o en la población del muestreo (4.2), y la base "
                     "normativa de la IA tiene documentos incorporados ({cu:base-normativa}).",
        normal=[
            ("A", "Presiona «Sugerencias IA» en la matriz de riesgos (Figura 30) o «Candidatos IA» en la tabla de la "
                  "población (Figura 32b)."),
            ("S", "Reúne el contexto: el perfil de la entidad y los cuestionarios de control interno para los riesgos, "
                  "o los elementos de la población y la materialidad para el muestreo."),
            ("S", "Enmascara los datos sensibles (RNF-07): conoce por su columna los valores que identifican a alguien "
                  "—la razón social de la entidad y de sus competidores, el equipo del encargo, los nombres y códigos de "
                  "los clientes—, los reemplaza en todo el contexto por marcadores estables (ENTIDAD, CLIENTE_001, "
                  "CLIENTE_002…) y guarda la tabla de correspondencias solo en memoria, durante esa solicitud. Los "
                  "montos no se enmascaran: sin los nombres no identifican a nadie."),
            ("S", "Envía el contexto enmascarado al servicio de IA, que recupera los fragmentos de las NIA más "
                  "pertinentes por similitud semántica y consulta a Gemini."),
            ("S", "Registra la consulta enmascarada y la respuesta para la trazabilidad académica; luego restituye los "
                  "valores reales con la tabla de correspondencias y la descarta."),
            ("S", "Muestra las sugerencias con la marca «IA», su referencia NIA y su justificación, sin guardarlas."),
            ("A", "Acepta, edita o descarta cada sugerencia."),
            ("S", "Guarda solo las aceptadas, con la marca de procedencia «sugerido por IA» (candado pedagógico)."),
        ],
        alternos=[
            ("4a", "El servicio de IA no responde o supera el tiempo de espera: el sistema lo informa, descarta la tabla "
                   "de correspondencias y el usuario continúa manualmente."),
            ("6a", "La IA no devuelve sugerencias: el sistema lo informa."),
            ("7a", "Descarta todas las sugerencias: no se guarda nada."),
        ],
        postcondicion="Ni el servicio de IA ni Gemini reciben datos sensibles reales; las sugerencias aceptadas conservan "
                      "la marca de IA aunque luego se editen, y cada consulta queda registrada.",
    ),
]

UML_INTRO = (
    "Los diagramas UML de la etapa de diseño se actualizaron para reflejar el sistema construido; cada uno reemplaza a "
    "su versión anterior en el documento."
)

# (archivo en uml/, subtítulo de la sección, título de la figura, texto; {f} es el número de figura)
DIAGRAMAS_UML = [
    ("resumen_clases_1", "Diagrama de clases", "Diagrama de clases (vista 1 de 3): seguridad, proyectos y revisión",
     "El modelo de dominio se presenta en tres vistas, con los atributos de cada clase y las enumeraciones que definen "
     "sus valores. La Figura {f} reúne la seguridad, los proyectos con su equipo y el flujo de revisión. El rol de la "
     "membresía distingue a los revisores (Gerente, Supervisor) de los operativos (Senior, Junior): respecto de la "
     "versión de diseño, esos roles dejaron de ser subclases de Usuario y pasaron a ser un atributo de la membresía en "
     "cada proyecto (RBAC dinámico). El estado de cada sub-fase toma los valores Preparado, Aprobado u Observado —el "
     "valor nulo representa «Por iniciar»— y cada transición queda en el historial. Se incorporan, además, las "
     "invitaciones, las notificaciones, la evaluación académica y la bitácora de trazabilidad."),
    ("resumen_clases_2", None, "Diagrama de clases (vista 2 de 3): contenido de las sub-fases",
     "La Figura {f} muestra el contenido de cada sub-fase: los formularios de las fases 1 y 2 con sus listas "
     "(competidores, equipo del encargo, sucursales y entregables), la materialidad, el muestreo con su población y su "
     "muestra, la matriz de riesgos y el MPA. Las marcas sugeridoPorIa y candidatoIa registran la procedencia de cada "
     "sugerencia de la IA, independiente de la decisión del usuario."),
    ("resumen_clases_3", None, "Diagrama de clases (vista 3 de 3): papeles de trabajo, hallazgos y módulo de IA",
     "La Figura {f} reúne los papeles de trabajo, los hallazgos y el módulo de IA. Los cuestionarios de control interno "
     "y los flujogramas se registran como evidencias asociadas a un ciclo de negocio, en lugar de preguntas y "
     "respuestas; la base normativa de la IA se forma con documentos del diccionario, cuyos fragmentos vectoriales se "
     "eliminan junto con el documento, y cada consulta a la IA queda registrada ya enmascarada."),
    ("resumen_secuencia_ia", "Diagrama de secuencia de la asistencia de IA",
     "Diagrama de secuencia: asistencia de IA con RAG",
     "La Figura {f} detalla la asistencia de IA en la evaluación de riesgos. A diferencia de la versión de diseño, el "
     "orquestador se separa en un microservicio Python que recupera las NIA por similitud semántica en pgvector antes "
     "de consultar a Gemini. Antes de que el contexto salga del sistema, el backend reemplaza los datos sensibles —la "
     "razón social y los nombres y códigos de clientes— por marcadores estables y guarda la tabla de correspondencias "
     "solo en memoria; al recibir la respuesta restituye los valores reales y la descarta. Cada consulta se registra, "
     "ya enmascarada, para la trazabilidad académica, y ninguna sugerencia se guarda sin la confirmación del usuario "
     "(candado pedagógico). Los candidatos a partidas específicas del muestreo siguen el mismo patrón."),
    ("resumen_secuencia_mpa", "Diagrama de secuencia de la generación del MPA",
     "Diagrama de secuencia: generación y cierre del MPA",
     "La Figura {f} muestra la generación del MPA. El documento Word se construye por código con Apache POI a partir de "
     "los datos de las sub-fases, sin plantilla ni imágenes incrustadas (los flujogramas se listan como anexo); la "
     "versión final se sube al sistema, que la registra y la bloquea, y el cierre formal ocurre con la aprobación de la "
     "sub-fase 5.2."),
    ("despliegue", "Diagrama de despliegue", "Diagrama de despliegue: infraestructura del sistema en Google Cloud",
     "La Figura {f} presenta la infraestructura del sistema en Google Cloud Platform. El frontend se sirve como "
     "archivos estáticos desde Firebase Hosting; el backend y el servicio de IA se ejecutan como contenedores en Cloud "
     "Run, que escala según la demanda; la base de datos PostgreSQL 18 con pgvector reside en Cloud SQL y los archivos, "
     "en Cloud Storage. Los usuarios acceden desde el navegador, sin instalar nada, y la plataforma se mantiene y "
     "actualiza de forma centralizada, lo que corresponde al modelo SaaS. Frente a la versión de diseño, se agrega el "
     "servicio de IA como segundo servicio de Cloud Run, accesible solo desde el backend, y la base de datos se define "
     "como PostgreSQL con pgvector (se descarta MySQL)."),
]
