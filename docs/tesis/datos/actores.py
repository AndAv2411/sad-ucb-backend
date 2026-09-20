"""Actores, módulos y flujos alternos comunes de los casos de uso de SAD-UCB."""

ACTORES = [
    dict(
        nombre="Visitante",
        tipo="Primario",
        descripcion="Persona que todavía no inició sesión. Puede registrarse e iniciar sesión.",
        equivalencia="No figuraba en el diseño inicial.",
    ),
    dict(
        nombre="Usuario autenticado",
        tipo="Primario (generalización)",
        descripcion=(
            "Cualquier persona con cuenta activa y sesión iniciada, sea cual sea su rol de sistema. "
            "Consulta su panel, crea proyectos, responde invitaciones, consulta el diccionario y sus notificaciones, "
            "y administra su propia contraseña."
        ),
        equivalencia="Estudiante o Docente, en las funciones comunes a ambos.",
    ),
    dict(
        nombre="Administrador del sistema",
        tipo="Primario",
        descripcion=(
            "Rol de sistema de la Dirección de Carrera o TI. Gestiona las cuentas y el diccionario normativo, y consulta "
            "la bitácora del sistema. Ve todos los proyectos, pero **solo en modo lectura**: no puede preparar, aprobar "
            "ni observar fases, ni editar su contenido, en proyectos donde no es miembro. Es el único que puede borrar "
            "proyectos desde la interfaz. Puede haber varios administradores, y cualquiera puede suspender a otro: la "
            "acción es reversible y queda registrada."
        ),
        equivalencia="Administrador académico (marco teórico); no figuraba en el diagrama inicial.",
    ),
    dict(
        nombre="Miembro del proyecto",
        tipo="Primario (generalización)",
        descripcion=(
            "Usuario con un rol en un proyecto concreto: Gerente, Supervisor, Senior o Junior. Registra el contenido de "
            "las sub-fases, sube archivos, registra hallazgos, invita a otras personas y edita los datos del proyecto. "
            "El rol es por proyecto: una misma persona puede ser Senior en un proyecto y Gerente en otro."
        ),
        equivalencia="Estudiante o Docente dentro de un proyecto.",
    ),
    dict(
        nombre="Revisor",
        tipo="Primario",
        descripcion=(
            "Miembro con rol Gerente o Supervisor. Aprueba u observa las sub-fases, cambia el rol de los demás "
            "miembros y califica al equipo. El docente participa con este rol en los proyectos de sus estudiantes."
        ),
        equivalencia="Docente «Rol Superior».",
    ),
    dict(
        nombre="Operativo",
        tipo="Primario",
        descripcion="Miembro con rol Senior o Junior. Envía las sub-fases a revisión una vez que termina su contenido.",
        equivalencia="Estudiante «Rol Operativo».",
    ),
    dict(
        nombre="Servicio de IA",
        tipo="Secundario (externo)",
        descripcion=(
            "Microservicio de inteligencia artificial (Python, FastAPI y LangChain) que recupera fragmentos de las NIA "
            "por similitud semántica (pgvector) y consulta el modelo Gemini. Solo sugiere: toda sugerencia requiere "
            "confirmación del usuario (candado pedagógico). Por implementar."
        ),
        equivalencia="API Gemini «IA Externa».",
    ),
]

# Generalizaciones entre actores (hijo, padre).
GENERALIZACIONES = [
    ("Administrador del sistema", "Usuario autenticado"),
    ("Miembro del proyecto", "Usuario autenticado"),
    ("Revisor", "Miembro del proyecto"),
    ("Operativo", "Miembro del proyecto"),
]

MODULOS = [
    "Acceso y cuenta",
    "Administración del sistema",
    "Proyectos y equipo",
    "Revisión de sub-fases",
    "Contenido de las fases 1 a 3",
    "Fase 4: materialidad, riesgos y muestreo",
    "Fase 5 y funciones transversales",
]

FLUJOS_COMUNES = [
    (
        "FA-1",
        "Sesión expirada",
        "El sistema renueva la sesión de forma transparente con el token de renovación. Si la renovación no es posible, "
        "muestra «Tu sesión expiró. Inicia sesión de nuevo.» y, tras el inicio de sesión, regresa a la pantalla en la "
        "que estaba el usuario.",
    ),
    (
        "FA-2",
        "Sin permiso",
        "Si el usuario no tiene el rol requerido o no es miembro del proyecto, el sistema no ejecuta la acción y muestra "
        "«No tienes permiso para esta acción.». En la interfaz, las acciones no permitidas aparecen deshabilitadas.",
    ),
    (
        "FA-3",
        "Servidor no disponible o demora",
        "El sistema informa «El servidor tardó demasiado en responder…» o que no pudo conectarse, y permite reintentar "
        "sin perder lo escrito.",
    ),
    (
        "FA-4",
        "Error de carga",
        "Si una pantalla no puede cargar sus datos, el sistema muestra el motivo con las opciones «Reintentar» y "
        "«Volver».",
    ),
    (
        "FA-5",
        "Edición concurrente",
        "En los formularios de las sub-fases 1.1, 1.2, 2.1, 2.2 y 4.1, si otra persona guardó la misma sub-fase mientras "
        "el usuario editaba, el sistema no aplica el cambio y muestra «Otra persona guardó esta fase al mismo tiempo y tu "
        "cambio no se aplicó…» con el botón «Recargar».",
    ),
    (
        "FA-6",
        "Sub-fase aprobada",
        "Una sub-fase en estado Aprobado queda bloqueada: formularios y bloques de archivos pasan a solo lectura (solo "
        "se permite descargar) y el sistema rechaza cualquier modificación.",
    ),
]
