"""Módulo 1 — Acceso y cuenta."""

CASOS = [
    dict(
        id="registrarse",
        nombre="Registrarse",
        actores=["Visitante"],
        tipo="Primario, esencial",
        proposito="Crear una cuenta en el sistema para poder participar en proyectos de auditoría.",
        resumen=(
            "El visitante completa el formulario de registro. El sistema valida los datos y la política de contraseñas, "
            "crea la cuenta con rol de sistema Usuario e inicia la sesión automáticamente."
        ),
        rf=["RF-01"], hu=["HU-01"], figuras=["14"],
        estado="Implementado",
        precondiciones=[
            "El visitante no tiene una sesión iniciada.",
            "El correo que usará no está registrado en el sistema.",
        ],
        normal=[
            ("A", "El visitante, desde la pantalla de inicio de sesión, selecciona «¿No tienes cuenta? Regístrate»."),
            ("S", "El sistema muestra la pantalla «Crear cuenta» con los campos Nombre completo, Correo, Contraseña y "
                  "Confirmar contraseña (Figura 14)."),
            ("A", "El visitante completa los cuatro campos y presiona «Registrarme»."),
            ("S", "El sistema valida los datos: nombre obligatorio, correo con formato válido, contraseña de 8 a 72 "
                  "caracteres con al menos una letra y un número, y confirmación coincidente."),
            ("S", "El sistema crea la cuenta con rol de sistema Usuario, en estado activo, y almacena la contraseña "
                  "cifrada."),
            ("S", "El sistema inicia la sesión automáticamente ({cu:iniciar-sesion}), muestra «¡Bienvenido! Tu cuenta "
                  "quedó creada y ya iniciaste sesión.» y presenta el panel principal (Figura 15)."),
        ],
        alternos=[
            ("4a", "Datos incompletos o inválidos: el sistema señala cada campo con su mensaje («Ingresa tu nombre», "
                   "«Correo inválido», «Mínimo 8 caracteres», «Debe incluir al menos una letra», «Debe incluir al menos "
                   "un número», «Las contraseñas no coinciden») y no envía el formulario. Regresa al paso 3."),
            ("4b", "La contraseña supera el límite admitido por usar muchos caracteres acentuados o especiales: «Demasiado "
                   "larga: usa menos caracteres acentuados o especiales». Regresa al paso 3."),
            ("5a", "El correo ya pertenece a otra cuenta: el sistema informa que el correo ya está registrado y no crea la "
                   "cuenta. Regresa al paso 3."),
            ("1a", "El visitante ya tenía una sesión activa: al abrir la pantalla de registro, el sistema lo dirige al "
                   "panel principal."),
        ],
        postcondiciones=[
            "La cuenta existe, activa y con rol de sistema Usuario.",
            "El usuario queda con la sesión iniciada y puede crear proyectos o recibir invitaciones.",
        ],
        incluye=["iniciar-sesion"],
        endpoints=["POST /api/v1/auth/register"],
    ),
    dict(
        id="iniciar-sesion",
        nombre="Iniciar sesión",
        actores=["Visitante"],
        tipo="Primario, esencial",
        proposito="Acceder al sistema de forma segura con las credenciales de la cuenta.",
        resumen=(
            "El visitante ingresa su correo y su contraseña. El sistema verifica las credenciales y que la cuenta esté "
            "activa, emite un token de acceso (30 minutos) y uno de renovación (7 días) y muestra el panel principal."
        ),
        rf=["RF-01"], hu=["HU-01"], figuras=["13", "15"],
        estado="Implementado",
        precondiciones=["La cuenta del visitante existe y está activa."],
        normal=[
            ("A", "El visitante accede a la dirección del sistema."),
            ("S", "El sistema muestra la pantalla «Iniciar sesión» con los campos Correo y Contraseña (Figura 13)."),
            ("A", "El visitante ingresa su correo y su contraseña y presiona «Entrar»."),
            ("S", "El sistema verifica las credenciales y que la cuenta esté activa."),
            ("S", "El sistema emite un token de acceso (vigencia de 30 minutos) y un token de renovación (vigencia de 7 "
                  "días), obtiene el perfil del usuario y presenta el panel principal (Figura 15), o la pantalla que el "
                  "usuario había solicitado antes de iniciar sesión."),
        ],
        alternos=[
            ("3a", "Algún campo está vacío: «Ingresa tu correo» o «Ingresa tu contraseña». Regresa al paso 3."),
            ("4a", "Credenciales incorrectas o cuenta desactivada: el sistema muestra «Email o contraseña incorrectos», sin "
                   "indicar cuál de los datos falló, y permanece en la pantalla. Regresa al paso 3."),
            ("4b", "El servidor no responde: flujo alterno común FA-3."),
            ("5a", "Durante el uso posterior, cuando el token de acceso vence, el sistema lo renueva de forma transparente "
                   "con el token de renovación, que se reemplaza en cada uso. Si la renovación falla, se aplica FA-1."),
        ],
        postcondiciones=[
            "El usuario queda autenticado; cada petición posterior se autoriza con su token de acceso.",
            "Los permisos se verifican contra el rol vigente en la base de datos en cada petición, de modo que un cambio "
            "de rol o una desactivación tienen efecto inmediato.",
        ],
        endpoints=["POST /api/v1/auth/login", "POST /api/v1/auth/refresh", "GET /api/v1/auth/me"],
    ),
    dict(
        id="cerrar-sesion",
        nombre="Cerrar sesión",
        actores=["Usuario autenticado"],
        tipo="Primario, esencial",
        proposito="Terminar la sesión de forma segura.",
        resumen=(
            "Desde el menú de su avatar, el usuario confirma el cierre de sesión. El sistema revoca el token de acceso, "
            "elimina las credenciales guardadas en el navegador y muestra la pantalla de inicio de sesión."
        ),
        rf=["RF-01"], hu=["HU-01"], figuras=["15", "13"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario abre el menú de su avatar en la barra de navegación y selecciona «Cerrar sesión»."),
            ("S", "El sistema solicita confirmación: «¿Seguro que quieres salir? Se perderá cualquier cambio sin "
                  "guardar.»."),
            ("A", "El usuario confirma con «Cerrar sesión»."),
            ("S", "El sistema revoca el token de acceso actual, elimina los tokens y los datos en caché del navegador y "
                  "muestra la pantalla de inicio de sesión (Figura 13)."),
        ],
        alternos=[
            ("3a", "El usuario presiona «Cancelar»: el sistema cierra el diálogo y la sesión continúa."),
            ("4a", "La comunicación con el servidor falla: el sistema elimina igualmente la sesión local y muestra la "
                   "pantalla de inicio de sesión."),
        ],
        postcondiciones=["El token de acceso revocado ya no autoriza ninguna petición.",
                         "El navegador ya no conserva credenciales de la sesión."],
        endpoints=["POST /api/v1/auth/logout"],
    ),
    dict(
        id="perfil",
        nombre="Consultar perfil y cambiar contraseña",
        actores=["Usuario autenticado"],
        tipo="Primario",
        proposito="Consultar los datos de la propia cuenta y reemplazar la contraseña por una nueva.",
        resumen=(
            "El usuario abre su perfil, que muestra nombre, correo, rol de sistema y estado. Puede cambiar su contraseña "
            "indicando la actual y la nueva. El sistema cierra todas las demás sesiones abiertas y mantiene la del "
            "dispositivo actual."
        ),
        rf=["RF-01"], hu=["HU-01"], figuras=["28"],
        estado="Implementado",
        precondiciones=["El usuario tiene una sesión iniciada."],
        normal=[
            ("A", "El usuario selecciona «Perfil» en el menú de su avatar."),
            ("S", "El sistema muestra el perfil con los datos de solo lectura (nombre, correo, rol de sistema y estado) y "
                  "la tarjeta «Seguridad» para cambiar la contraseña (Figura 28)."),
            ("A", "El usuario ingresa la contraseña actual, la contraseña nueva y su repetición, y presiona «Cambiar "
                  "contraseña»."),
            ("S", "El sistema valida que la contraseña nueva cumpla la política (8 a 72 caracteres, al menos una letra y "
                  "un número), que coincida con su repetición y que sea distinta de la actual."),
            ("S", "El sistema verifica la contraseña actual, guarda la nueva cifrada e invalida todos los tokens emitidos "
                  "antes del cambio."),
            ("S", "El sistema vuelve a iniciar la sesión en el dispositivo actual y muestra «Contraseña actualizada. Se "
                  "cerraron tus sesiones en otros dispositivos; en este sigues conectado.»."),
        ],
        alternos=[
            ("2a", "El usuario solo consulta sus datos: el caso de uso termina en el paso 2. El nombre y el correo no se "
                   "editan desde el perfil; los modifica el Administrador del sistema ({cu:gestionar-usuarios})."),
            ("4a", "La contraseña nueva no cumple la política o no coincide con su repetición: el sistema muestra el "
                   "mensaje bajo el campo. Regresa al paso 3."),
            ("4b", "La contraseña nueva es igual a la actual: «La contraseña nueva debe ser distinta de la actual.». "
                   "Regresa al paso 3."),
            ("5a", "La contraseña actual es incorrecta: «La contraseña actual no es correcta.», bajo el campo Contraseña "
                   "actual. Regresa al paso 3."),
        ],
        postcondiciones=[
            "La contraseña nueva queda vigente.",
            "Las sesiones abiertas en otros dispositivos quedan cerradas.",
        ],
        endpoints=["GET /api/v1/auth/me", "POST /api/v1/auth/cambiar-password"],
    ),
]
