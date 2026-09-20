"""Módulo 3 — Proyectos y equipo."""

CASOS = [
    dict(
        id="panel",
        nombre="Consultar el panel principal",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Ver de un vistazo el estado de los propios proyectos, las invitaciones pendientes y las "
                  "notificaciones sin leer.",
        resumen=(
            "Al iniciar sesión, el sistema muestra el panel con los contadores de proyectos por estado, los proyectos "
            "recientes, las notificaciones sin leer y, si las hay, las invitaciones pendientes."
        ),
        rf=[], hu=["HU-04"], figuras=["15", "20"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario inicia sesión o selecciona «Panel» en la barra de navegación."),
            ("S", "El sistema muestra el panel (Figura 15; Figura 20 para el Administrador del sistema, que además ve "
                  "«Usuarios» en la barra) con el saludo, el botón «Nuevo proyecto» y tres tarjetas: «Proyectos por "
                  "estado» (Por iniciar, En proceso, En revisión y Terminado), «Proyectos recientes» (hasta cinco) y "
                  "«Notificaciones» (hasta tres sin leer)."),
            ("A", "El usuario selecciona un proyecto reciente."),
            ("S", "El sistema muestra la página del proyecto (Figura 17)."),
        ],
        alternos=[
            ("2a", "Hay invitaciones pendientes: el sistema muestra además el bloque de invitaciones "
                   "({cu:responder-invitacion})."),
            ("2b", "El usuario no participa en ningún proyecto: «Sin proyectos todavía.». Sin notificaciones sin leer: "
                   "«Nada pendiente.»."),
            ("3a", "El usuario selecciona una notificación: el sistema la marca como leída y abre la sub-fase o el "
                   "proyecto al que se refiere ({cu:notificaciones})."),
            ("3b", "El usuario presiona «Nuevo proyecto» ({cu:crear-proyecto}) o «Ver todos los proyectos» "
                   "({cu:buscar-proyectos})."),
        ],
        postcondiciones=["No hay cambios en el sistema (consulta)."],
        nota="El panel resume siempre los proyectos del propio usuario, también en el caso del Administrador del sistema.",
        endpoints=["GET /api/v1/dashboard"],
    ),
    dict(
        id="crear-proyecto",
        nombre="Crear proyecto",
        actores=["Usuario autenticado"],
        tipo="Primario, esencial",
        proposito="Iniciar un nuevo encargo de auditoría y conformar el equipo de trabajo.",
        resumen=(
            "El usuario registra los datos generales del encargo, elige su propio rol y, si lo desea, invita a otras "
            "personas por correo. El sistema crea el proyecto con sus 11 sub-fases y registra al creador como miembro."
        ),
        rf=["RF-02"], hu=["HU-02"], figuras=["16", "17"],
        estado="Implementado",
        precondiciones=[
            "El usuario tiene una sesión iniciada.",
            "Las personas que se invitarán ya tienen una cuenta en el sistema.",
        ],
        normal=[
            ("A", "El usuario presiona «Nuevo proyecto», desde el panel o desde la lista de proyectos."),
            ("S", "El sistema muestra el formulario «Datos generales» y la tarjeta opcional «Invitar al equipo» "
                  "(Figura 16), con el período académico del semestre en curso ya sugerido."),
            ("A", "El usuario ingresa el nombre del proyecto, la razón social de la entidad auditada, las fechas de "
                  "inicio y fin, las horas presupuestadas, la moneda (Bs. o US$), el período académico (año y semestre) y "
                  "su rol en el proyecto: Gerente o Supervisor (revisor) o Senior o Junior (operativo)."),
            ("A", "Opcionalmente, el usuario agrega invitaciones escribiendo el correo y el rol de cada integrante y "
                  "presionando «Agregar»."),
            ("A", "El usuario presiona «Crear proyecto»."),
            ("S", "El sistema valida los datos, crea el proyecto en estado Por iniciar, genera las 11 sub-fases sin estado "
                  "y registra al creador como miembro con el rol elegido."),
            ("S", "El sistema envía cada invitación de la lista ({cu:invitar}), muestra «Proyecto creado. Se creó \"X\" "
                  "con sus 11 sub-fases.» y presenta la página del proyecto (Figura 17)."),
        ],
        alternos=[
            ("3a", "Faltan datos obligatorios o son inválidos: «Ingresa el nombre del proyecto», «Ingresa la razón social "
                   "de la entidad auditada», «Selecciona la fecha de inicio», «Selecciona tu rol en el proyecto», «No "
                   "puede ser negativo». Regresa al paso 3."),
            ("3b", "La fecha de fin es anterior a la de inicio: «La fecha de fin no puede ser anterior a la de inicio». "
                   "Regresa al paso 3."),
            ("4a", "El correo tiene un formato inválido o ya está en la lista: «Correo inválido» o «Ese correo ya está en "
                   "la lista.»."),
            ("5a", "El usuario presiona «Cancelar»: el sistema vuelve a la lista de proyectos sin crear nada."),
            ("7a", "Alguna invitación no puede enviarse porque el correo no tiene cuenta, la persona ya es miembro o ya "
                   "fue invitada: el proyecto queda creado igualmente y el sistema muestra «Invitaciones con problemas» "
                   "con el motivo de cada correo."),
        ],
        postcondiciones=[
            "El proyecto existe con 11 sub-fases en estado Por iniciar.",
            "El creador es miembro del proyecto con el rol que eligió.",
            "Las invitaciones enviadas quedan pendientes de respuesta.",
        ],
        endpoints=["POST /api/v1/proyectos"],
    ),
    dict(
        id="buscar-proyectos",
        nombre="Consultar y buscar proyectos",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Localizar los proyectos en los que el usuario participa (o todos, en el caso del Administrador del sistema).",
        resumen=(
            "El sistema lista los proyectos en páginas; el usuario puede buscar por nombre o entidad auditada y filtrar "
            "por período académico y por estado."
        ),
        rf=[], hu=["HU-04"], figuras=["19", "17"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario selecciona «Proyectos» en la barra de navegación."),
            ("S", "El sistema muestra la tabla paginada con nombre, entidad auditada, período y estado de cada proyecto "
                  "(Figura 19). Un usuario ve solo los proyectos de los que es miembro; el Administrador del sistema los ve "
                  "todos."),
            ("A", "El usuario escribe en «Buscar por nombre o entidad auditada» y, si lo desea, elige un período y un "
                  "estado."),
            ("S", "El sistema aplica los filtros y actualiza la tabla y la paginación."),
            ("A", "El usuario selecciona un proyecto."),
            ("S", "El sistema muestra la página del proyecto (Figura 17)."),
        ],
        alternos=[
            ("2a", "El usuario todavía no participa en ningún proyecto: «Todavía no participas en ningún proyecto. Crea "
                   "uno o espera a que un colega te invite a su equipo.», con la opción «Crear el primero» "
                   "({cu:crear-proyecto})."),
            ("3a", "El usuario elige el período «Sin período asignado»: el sistema lista los proyectos que no tienen "
                   "período."),
            ("4a", "Ningún proyecto coincide: «Ningún proyecto coincide con la búsqueda», con la opción «Limpiar "
                   "filtros»."),
        ],
        postcondiciones=["No hay cambios en el sistema (consulta)."],
        endpoints=["GET /api/v1/proyectos", "GET /api/v1/proyectos/periodos"],
    ),
    dict(
        id="editar-proyecto",
        nombre="Editar datos del proyecto",
        actores=["Miembro del proyecto"],
        tipo="Secundario",
        proposito="Corregir o actualizar los datos generales del encargo.",
        resumen="Un miembro modifica nombre, entidad auditada, fechas, horas presupuestadas, moneda o período académico.",
        rf=[], hu=["HU-02", "HU-03"], figuras=["17"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "El miembro presiona «Editar» en la cabecera de la página del proyecto (Figura 17)."),
            ("S", "El sistema muestra el diálogo con los datos actuales: nombre, razón social, fechas, horas "
                  "presupuestadas, moneda y período académico."),
            ("A", "El miembro modifica los datos y presiona «Guardar cambios»."),
            ("S", "El sistema valida y guarda los datos, muestra «Se guardaron los datos del proyecto.» y actualiza la "
                  "página."),
        ],
        alternos=[
            ("3a", "El miembro desmarca «Asignar un período académico»: el sistema advierte que el proyecto quedará sin "
                   "cohorte y aparecerá bajo «Sin período asignado»."),
            ("4a", "Los datos son inválidos (campos vacíos o fechas invertidas): el sistema muestra el mensaje en el "
                   "diálogo. Regresa al paso 3."),
        ],
        postcondiciones=["Los datos generales del proyecto quedan actualizados."],
        endpoints=["GET /api/v1/proyectos/{id}", "PUT /api/v1/proyectos/{id}"],
    ),
    dict(
        id="invitar",
        nombre="Invitar miembros y gestionar invitaciones enviadas",
        actores=["Miembro del proyecto"],
        tipo="Primario",
        proposito="Sumar personas al equipo con un rol propuesto y cancelar invitaciones enviadas por error.",
        resumen=(
            "Desde el panel Equipo, un miembro invita a una persona por su correo con un rol. El sistema registra la "
            "invitación como pendiente y notifica al invitado. El miembro también consulta el historial de invitaciones "
            "y puede cancelar las que siguen pendientes."
        ),
        rf=["RF-02"], hu=["HU-02"], figuras=["17", "16"],
        estado="Implementado",
        precondiciones=[
            "El usuario es miembro del proyecto.",
            "La persona invitada tiene una cuenta en el sistema.",
        ],
        normal=[
            ("A", "En la página del proyecto (Figura 17), el miembro abre el panel «Equipo» y selecciona «Invitar a "
                  "alguien más»."),
            ("A", "El miembro escribe el correo de la persona, elige el rol que tendrá y confirma."),
            ("S", "El sistema verifica que exista una cuenta con ese correo, que la persona no sea ya miembro y que no "
                  "tenga otra invitación pendiente en el proyecto."),
            ("S", "El sistema registra la invitación como pendiente, notifica al invitado («{nombre} te invitó a unirte a "
                  "\"{proyecto}\" como {rol}»), muestra «Invitación enviada» y la agrega a «Invitaciones enviadas»."),
        ],
        alternos=[
            ("3a", "No existe una cuenta con ese correo: «No existe una cuenta con el correo: X». La persona debe "
                   "registrarse primero ({cu:registrarse})."),
            ("3b", "La persona ya es miembro o ya tiene una invitación pendiente: el sistema lo informa y no crea otra "
                   "invitación."),
            ("4a", "Cancelar una invitación pendiente: el miembro presiona la X de la invitación y confirma «Se eliminará "
                   "la invitación a X. No queda registro de que la enviaste.». El sistema la elimina y muestra «Se canceló "
                   "la invitación.»."),
            ("4b", "La invitación ya fue aceptada o rechazada: el sistema no permite cancelarla («Invitación ya "
                   "respondida»)."),
        ],
        postcondiciones=[
            "La invitación queda registrada como pendiente y notificada, o eliminada si se canceló.",
            "El invitado no es miembro hasta que acepte ({cu:responder-invitacion}).",
        ],
        endpoints=["POST /api/v1/proyectos/{id}/invitaciones", "GET /api/v1/proyectos/{id}/invitaciones",
                   "DELETE /api/v1/invitaciones/{id}"],
    ),
    dict(
        id="responder-invitacion",
        nombre="Responder una invitación",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Aceptar o rechazar la invitación a formar parte de un proyecto.",
        resumen=(
            "El usuario invitado ve sus invitaciones pendientes en el panel y las acepta o rechaza. Al aceptar, el "
            "sistema lo registra como miembro con el rol propuesto."
        ),
        rf=["RF-02"], hu=[], figuras=["15"],
        estado="Implementado",
        precondiciones=["El usuario tiene al menos una invitación pendiente."],
        normal=[
            ("A", "El usuario abre el panel principal."),
            ("S", "El sistema muestra el bloque de invitaciones pendientes, cada una con «{invitado por} te invitó a "
                  "{proyecto}», el rol propuesto y los botones «Aceptar» y «Rechazar» (Figura 15)."),
            ("A", "El usuario presiona «Aceptar»."),
            ("S", "El sistema marca la invitación como aceptada, registra al usuario como miembro del proyecto con el rol "
                  "propuesto, muestra «Invitación aceptada. Te uniste a \"X\".» y agrega el proyecto a su lista."),
        ],
        alternos=[
            ("3a", "El usuario presiona «Rechazar»: el sistema marca la invitación como rechazada, no crea la membresía y "
                   "muestra «Rechazaste la invitación a \"X\".»."),
            ("4a", "La invitación fue cancelada o ya había sido respondida: el sistema informa el error y actualiza el "
                   "bloque."),
        ],
        postcondiciones=[
            "Si aceptó, el usuario es miembro del proyecto con el rol propuesto.",
            "Si rechazó, el usuario no obtiene acceso al proyecto.",
        ],
        endpoints=["GET /api/v1/invitaciones", "POST /api/v1/invitaciones/{id}/aceptar",
                   "POST /api/v1/invitaciones/{id}/rechazar"],
    ),
    dict(
        id="cambiar-rol",
        nombre="Cambiar el rol de un miembro",
        actores=["Revisor"],
        tipo="Secundario",
        proposito="Reasignar responsabilidades dentro del equipo sin romper el flujo de aprobación.",
        resumen=(
            "Un revisor cambia el rol de otro miembro. El sistema impide que alguien cambie su propio rol y que el "
            "proyecto quede sin revisores o sin operativos."
        ),
        rf=["RF-02"], hu=["HU-02"], figuras=["17"],
        estado="Implementado",
        precondiciones=[
            "El usuario es revisor (Gerente o Supervisor) del proyecto.",
            "El miembro que se modificará es otra persona.",
        ],
        normal=[
            ("A", "En el panel «Equipo», el revisor presiona el botón de cambio de rol en la fila de un miembro."),
            ("S", "El sistema muestra el diálogo «Rol de {nombre}» con los cuatro roles y deshabilita, con su motivo, los "
                  "que dejarían al proyecto sin revisor o sin operativo."),
            ("A", "El revisor elige el nuevo rol y presiona «Guardar rol»."),
            ("S", "El sistema guarda el cambio, muestra «Rol actualizado. {nombre} ahora es {rol}» y actualiza la "
                  "lista."),
        ],
        alternos=[
            ("1a", "En su propia fila, el botón aparece deshabilitado: «No puedes cambiarte el rol a ti mismo. Pídeselo a "
                   "otro revisor del proyecto.»."),
            ("1b", "El usuario es operativo: el botón aparece deshabilitado con «Solo un revisor del proyecto (gerente o "
                   "supervisor) puede cambiar roles.»."),
            ("2a", "El miembro es el único revisor («Es el único revisor del proyecto: sin al menos uno, nadie podría "
                   "aprobar fases.») o el único operativo («…nadie podría preparar fases.»): esas opciones no se pueden "
                   "elegir."),
            ("4a", "El equipo cambió mientras tanto y el cambio rompería el balance de roles: el sistema lo rechaza con "
                   "«Balance de roles»."),
        ],
        postcondiciones=[
            "El miembro tiene el nuevo rol.",
            "Si el proyecto ya tenía al menos un revisor y un operativo, los sigue teniendo.",
        ],
        endpoints=["GET /api/v1/proyectos/{id}/miembros", "PUT /api/v1/proyectos/{id}/miembros/{usuarioId}"],
    ),
    dict(
        id="salir-proyecto",
        nombre="Salir del proyecto",
        actores=["Miembro del proyecto"],
        tipo="Secundario",
        proposito="Dejar de formar parte de un proyecto.",
        resumen=(
            "El miembro confirma su salida y el sistema elimina su membresía, salvo que sea el último miembro o que su "
            "salida deje al proyecto sin revisores o sin operativos."
        ),
        rf=["RF-02"], hu=[], figuras=["17", "19"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "En el panel «Equipo», el miembro presiona «Salir del proyecto»."),
            ("S", "El sistema pide confirmación: «Vas a dejar de tener acceso a este proyecto. ¿Continuar?»."),
            ("A", "El miembro confirma."),
            ("S", "El sistema elimina su membresía, muestra «Saliste del proyecto.» y presenta la lista de proyectos "
                  "(Figura 19)."),
        ],
        alternos=[
            ("3a", "El miembro cancela: permanece en el proyecto."),
            ("4a", "Es el último miembro del proyecto: el sistema lo impide («No se puede quitar al último miembro del "
                   "proyecto»)."),
            ("4b", "Es el único revisor o el único operativo de un proyecto que ya tenía ambos roles: el sistema lo "
                   "impide («Balance de roles»). Antes debe invitar a otra persona con ese rol ({cu:invitar})."),
        ],
        postcondiciones=["El usuario deja de ser miembro y pierde el acceso al proyecto."],
        endpoints=["DELETE /api/v1/proyectos/{id}/miembros/{usuarioId}"],
    ),
    dict(
        id="indice-fases",
        nombre="Consultar el índice de fases y el progreso",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Conocer el avance de la planificación y acceder a cada sub-fase.",
        resumen=(
            "El sistema muestra la página del proyecto con sus datos, el equipo, los hallazgos y las cinco fases de la "
            "planificación, cada una con su porcentaje de avance y el estado de sus sub-fases."
        ),
        rf=[], hu=["HU-05"], figuras=["17"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto (o Administrador del sistema)."],
        normal=[
            ("A", "El miembro abre un proyecto."),
            ("S", "El sistema muestra la página del proyecto (Figura 17): la cabecera con nombre, entidad y estado del "
                  "proyecto; los datos del encargo; los paneles de equipo y hallazgos; y «Fases de la planificación» con "
                  "las cinco fases, cada una con su porcentaje «iniciado» y sus sub-fases con código, nombre y estado."),
            ("A", "El miembro selecciona una sub-fase."),
            ("S", "El sistema muestra la pantalla de la sub-fase con su encabezado de estado y su contenido (Figuras 21 a "
                  "34)."),
        ],
        alternos=[
            ("2a", "El usuario no es miembro del proyecto: se aplica FA-2."),
            ("3a", "Cualquier sub-fase puede abrirse en cualquier momento; no existe desbloqueo secuencial entre fases."),
        ],
        postcondiciones=["No hay cambios en el sistema (consulta)."],
        nota="El porcentaje de cada fase cuenta las sub-fases que ya fueron enviadas a revisión al menos una vez. El "
             "estado del proyecto (Por iniciar, En proceso, En revisión o Terminado) lo calcula el sistema a partir del "
             "estado de sus sub-fases.",
        endpoints=["GET /api/v1/proyectos/{id}", "GET /api/v1/proyectos/{id}/fases",
                   "GET /api/v1/proyectos/{id}/miembros", "GET /api/v1/fases/{id}"],
    ),
]
