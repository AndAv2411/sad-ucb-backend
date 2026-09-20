"""Módulo 2 — Administración del sistema."""

CASOS = [
    dict(
        id="gestionar-usuarios",
        nombre="Gestionar cuentas de usuario",
        actores=["Administrador del sistema"],
        tipo="Primario, esencial",
        proposito="Controlar el acceso al sistema creando, editando, desactivando y reactivando cuentas.",
        resumen=(
            "El Administrador del sistema busca y filtra usuarios, crea cuentas eligiendo su rol de sistema, edita sus datos y "
            "desactiva o reactiva cuentas (borrado lógico). El sistema impide que el Administrador del sistema se desactive o "
            "se quite su propio rol, y que el sistema quede sin ningún Administrador del sistema activo."
        ),
        rf=["RF-02"], hu=["HU-21"], figuras=["20", "27"],
        estado="Implementado",
        precondiciones=["El usuario tiene la sesión iniciada como Administrador del sistema."],
        normal=[
            ("A", "El Administrador del sistema selecciona «Usuarios» en la barra de navegación (Figura 20)."),
            ("S", "El sistema muestra la lista paginada de usuarios con nombre, correo, rol, estado y acciones, junto con "
                  "la búsqueda por nombre o correo y el filtro Todos, Activos o Inactivos (Figura 27)."),
            ("A", "El Administrador del sistema presiona «Nuevo usuario», ingresa nombre, correo, contraseña inicial y rol de "
                  "sistema (Usuario o Superadmin) y confirma."),
            ("S", "El sistema valida los datos y la política de contraseñas, crea la cuenta activa y muestra «Usuario "
                  "creado. {nombre} ya puede iniciar sesión.»."),
            ("A", "Para modificar una cuenta, el Administrador del sistema presiona «Editar» en su fila, cambia nombre, correo, "
                  "rol o estado y guarda."),
            ("S", "El sistema valida y guarda los cambios y actualiza la lista."),
            ("A", "Para retirar el acceso a una persona, el Administrador del sistema presiona «Desactivar» y confirma el aviso "
                  "«{nombre} dejará de poder iniciar sesión, y sus sesiones abiertas se cerrarán…»."),
            ("S", "El sistema marca la cuenta como inactiva, sin eliminar sus datos ni sus membresías, e invalida sus "
                  "sesiones desde la siguiente petición."),
        ],
        alternos=[
            ("2a", "Búsqueda o filtro: el Administrador del sistema escribe un texto o elige un estado y el sistema filtra por "
                   "nombre o correo, sin distinguir mayúsculas. Si no hay resultados: «Ningún usuario coincide con la "
                   "búsqueda»."),
            ("4a", "El correo ya pertenece a otra cuenta: el sistema lo informa y no crea la cuenta. Regresa al paso 3."),
            ("4b", "La contraseña inicial no cumple la política: el sistema muestra los mensajes de validación. Regresa "
                   "al paso 3."),
            ("6a", "Sobre su propia cuenta, el sistema bloquea los campos Rol y Activo con el aviso «Es tu propia cuenta: "
                   "no puedes quitarte el rol de administrador ni desactivarte…»."),
            ("6b", "El cambio dejaría al sistema sin ningún Administrador del sistema activo: el sistema lo rechaza con «Esta "
                   "acción dejaría al sistema sin ningún ADMINISTRADOR activo.»."),
            ("6c", "El nuevo correo pertenece a otra cuenta: el sistema lo informa y no guarda el cambio."),
            ("7a", "En su propia fila, «Desactivar» aparece deshabilitado: «No puedes desactivar tu propia cuenta…»."),
            ("7b", "Reactivar: sobre una cuenta inactiva, el Administrador del sistema presiona «Reactivar» y el sistema la "
                   "marca activa sin pedir confirmación."),
        ],
        postcondiciones=[
            "Las cuentas quedan creadas, modificadas, desactivadas o reactivadas; una cuenta inactiva no puede iniciar "
            "sesión.",
            "El sistema conserva siempre al menos un Administrador del sistema activo.",
            "Toda alta, cambio de rol, suspensión o reactivación queda registrada en la bitácora "
            "({cu:consultar-bitacora}); si la cuenta afectada es de administración, los demás administradores activos "
            "reciben una notificación.",
        ],
        nota="La contraseña de una cuenta existente no se puede restablecer desde esta pantalla (ver anexo de "
             "trazabilidad, HU-21). El sistema admite varios administradores y uno puede suspender o degradar a otro: "
             "no hay jerarquía entre ellos, sino registro y aviso de lo que hacen.",
        endpoints=["GET /api/v1/usuarios", "POST /api/v1/usuarios", "PUT /api/v1/usuarios/{id}",
                   "DELETE /api/v1/usuarios/{id}"],
    ),
    dict(
        id="consultar-bitacora",
        nombre="Consultar la bitácora del sistema",
        actores=["Administrador del sistema"],
        tipo="Primario",
        proposito="Saber quién hizo qué y cuándo en las acciones sensibles de la plataforma.",
        resumen=(
            "El Administrador del sistema consulta el registro de acciones sensibles —transiciones de sub-fase, borrado "
            "de proyectos y administración de cuentas— y lo filtra por acción, por responsable y por rango de fechas. El "
            "registro es de solo lectura: el sistema lo escribe y nadie puede modificarlo ni borrarlo desde la interfaz."
        ),
        rf=[], hu=[], figuras=[],
        estado="Implementado",
        precondiciones=["El usuario tiene la sesión iniciada como Administrador del sistema."],
        normal=[
            ("A", "El Administrador del sistema selecciona «Bitácora» en la barra de navegación."),
            ("S", "El sistema muestra las entradas de la más reciente a la más antigua, con la fecha y hora, el correo "
                  "de quien ejecutó la acción, la acción en lenguaje corriente y su detalle."),
            ("A", "Para acotar la búsqueda, elige una acción del desplegable o indica un rango de fechas."),
            ("S", "El sistema aplica los filtros combinados y vuelve a paginar el resultado."),
        ],
        alternos=[
            ("2a", "Todavía no hay entradas: el sistema explica qué acciones se registran."),
            ("3a", "Ninguna entrada coincide con los filtros: el sistema lo informa y ofrece limpiarlos."),
            ("2b", "La cuenta que ejecutó una acción fue eliminada después: el sistema muestra su identificador en vez "
                   "del correo, para no perder el rastro."),
        ],
        postcondiciones=[
            "La consulta no modifica nada: la bitácora no admite alta, edición ni borrado desde la aplicación.",
        ],
        nota="El registro lo escribe la propia aplicación sobre su base de datos, de modo que quien tenga acceso "
             "directo al motor podría alterarlo. Un registro inalterable (por ejemplo, de solo anexado o replicado "
             "fuera del sistema, como plantea NIST SP 800-53 AU-9) queda fuera del alcance de este trabajo y se "
             "declara como limitación.",
        endpoints=["GET /api/v1/auditoria", "GET /api/v1/auditoria/acciones"],
    ),
    dict(
        id="gestionar-diccionario",
        nombre="Gestionar el diccionario normativo",
        actores=["Administrador del sistema"],
        tipo="Primario",
        proposito="Mantener el repositorio de documentos y videos de referencia disponible para todos los usuarios.",
        resumen=(
            "El Administrador del sistema agrega documentos (PDF, Word o Excel) o enlaces a videos, organizados por sección, y "
            "elimina los que ya no correspondan."
        ),
        rf=["RF-03", "RF-10"], hu=["HU-23"], figuras=["18"],
        estado="Implementado",
        precondiciones=["El usuario tiene la sesión iniciada como Administrador del sistema."],
        normal=[
            ("A", "El Administrador del sistema selecciona «Diccionario» en la barra de navegación."),
            ("S", "El sistema muestra el diccionario agrupado por sección, con las opciones «Agregar» y «Eliminar» "
                  "habilitadas para su rol (Figura 18)."),
            ("A", "El Administrador del sistema presiona «Agregar», elige el tipo Documento, selecciona el archivo, escribe el "
                  "nombre y la sección y confirma."),
            ("S", "El sistema valida el tipo y el tamaño del archivo, lo almacena, registra quién lo subió y cuándo, y lo "
                  "muestra en su sección."),
        ],
        alternos=[
            ("3a", "Tipo Video: el Administrador del sistema pega el enlace (YouTube, Vimeo, Drive u otro), escribe el nombre y "
                   "la sección y confirma. El sistema valida que el enlace empiece con http:// o https:// y registra el "
                   "video sin subir ningún archivo."),
            ("3b", "Falta el nombre o el archivo: «Escribe un nombre» o «Elige el archivo que se va a subir». Regresa al "
                   "paso 3."),
            ("4a", "Formato no permitido: «Formato no permitido. Se aceptan PDF, Word y Excel.». Regresa al paso 3."),
            ("4b", "El archivo supera los 25 MB: el sistema rechaza la carga. Regresa al paso 3."),
            ("2a", "Eliminar: el Administrador del sistema presiona «Eliminar» en un recurso y confirma «¿Eliminar "
                   "\"X\"? Deja de estar disponible para todos los usuarios…». El sistema elimina el registro y, si es "
                   "un documento, también el archivo almacenado."),
        ],
        postcondiciones=["El contenido del diccionario queda actualizado para todos los usuarios."],
        endpoints=["POST /api/v1/diccionario", "DELETE /api/v1/diccionario/{id}"],
    ),
    dict(
        id="eliminar-proyecto",
        nombre="Eliminar proyecto",
        actores=["Administrador del sistema"],
        tipo="Secundario",
        proposito="Borrar definitivamente un proyecto que no tiene trabajo aprobado.",
        resumen=(
            "Desde la página del proyecto, el Administrador del sistema confirma el borrado escribiendo el nombre del proyecto. "
            "El sistema elimina el proyecto y todo su contenido, salvo que tenga alguna sub-fase aprobada, y deja la "
            "acción registrada en la bitácora de trazabilidad."
        ),
        rf=[], hu=[], figuras=["17", "19"],
        estado="Implementado",
        precondiciones=[
            "El usuario tiene la sesión iniciada como Administrador del sistema.",
            "El proyecto no tiene ninguna sub-fase aprobada.",
        ],
        normal=[
            ("A", "El Administrador del sistema abre la página del proyecto (Figura 17) y, en la sección de borrado, presiona "
                  "«Borrar proyecto»."),
            ("S", "El sistema muestra un diálogo que explica lo que se perderá, indica cuántas sub-fases tienen contenido, "
                  "advierte que no hay papelera y pide escribir el nombre del proyecto."),
            ("A", "El Administrador del sistema escribe el nombre exacto del proyecto."),
            ("S", "El sistema habilita el botón «Borrar definitivamente»."),
            ("A", "El Administrador del sistema presiona «Borrar definitivamente»."),
            ("S", "El sistema elimina el proyecto con sus miembros, sub-fases, historial, contenido, archivos registrados, "
                  "ciclos, hallazgos, evaluaciones, invitaciones y notificaciones; registra la acción en la bitácora de "
                  "trazabilidad; muestra «Proyecto borrado» y presenta la lista de proyectos (Figura 19)."),
        ],
        alternos=[
            ("1a", "El proyecto tiene alguna sub-fase aprobada: el botón aparece deshabilitado con el motivo «Este "
                   "proyecto tiene fases aprobadas: es trabajo terminado y calificado, y no se puede borrar.»."),
            ("3a", "El nombre escrito no coincide: el botón permanece deshabilitado."),
            ("5a", "El Administrador del sistema cierra el diálogo: no se borra nada."),
            ("6a", "Otra persona aprobó una sub-fase mientras tanto: el sistema rechaza el borrado con «Proyecto con fases "
                   "aprobadas»."),
        ],
        postcondiciones=[
            "El proyecto y su contenido dejan de existir.",
            "La bitácora de trazabilidad conserva el registro de la eliminación.",
        ],
        nota="La API también permite esta acción a los revisores del proyecto; la interfaz la restringe al "
             "Administrador del sistema a propósito.",
        endpoints=["DELETE /api/v1/proyectos/{id}"],
    ),
    dict(
        id="indexar-nia",
        nombre="Gestionar la base normativa de la IA",
        actores=["Administrador del sistema", "Servicio de IA"],
        tipo="Secundario",
        proposito="Elegir qué documentos del diccionario consulta la IA, para que recupere las Normas Internacionales "
                  "de Auditoría por similitud semántica.",
        resumen=(
            "El Administrador del sistema marca un documento del diccionario para que la IA lo use. El servicio de IA extrae "
            "su texto, lo divide en fragmentos, calcula su representación vectorial y los almacena en la base "
            "vectorial, de donde se recuperarán al sugerir riesgos ({cu:ia-riesgos}). El documento puede retirarse de "
            "la base sin salir del diccionario."
        ),
        rf=[], hu=[], figuras=["18"], rnf=["RNF-06"],
        estado="Por implementar",
        precondiciones=[
            "El usuario inició sesión como Administrador del sistema.",
            "El documento está en el diccionario en formato PDF o Word (.docx).",
        ],
        normal=[
            ("A", "El Administrador del sistema presiona «Usar en la IA» en un documento del diccionario (Figura 18)."),
            ("S", "El sistema envía el archivo al servicio de IA y muestra «Indexando…» mientras dura."),
            ("S", "El Servicio de IA extrae el texto, lo divide en fragmentos, calcula el vector de cada fragmento y los "
                  "almacena en la tabla de fragmentos normativos, asociados al documento."),
            ("S", "El sistema marca el documento como parte de la base de la IA e informa cuántos fragmentos quedaron "
                  "indexados."),
        ],
        alternos=[
            ("1a", "Quitar un documento de la base: el servicio de IA borra sus fragmentos y el documento sigue en el "
                   "diccionario. Eliminar el documento del diccionario también elimina sus fragmentos."),
            ("2a", "El servicio de IA no está disponible: el sistema informa «El servicio de IA no está disponible en "
                   "este momento…»; el documento queda marcado con error y se puede reintentar. El resto del sistema "
                   "sigue funcionando con normalidad."),
            ("3a", "El documento no tiene texto extraíble (por ejemplo, un PDF escaneado): el sistema muestra el motivo "
                   "que dio el servicio de IA."),
            ("3b", "Falla la actualización de un documento ya incorporado: la IA sigue usando la versión anterior hasta "
                   "que se reintente."),
        ],
        postcondiciones=[
            "Las normas incorporadas quedan disponibles para la recuperación semántica.",
            "Todos los usuarios ven qué documentos del diccionario consulta la IA.",
        ],
        nota="La interfaz y el backend ya están implementados (migración V17, 11 de septiembre de 2026). Falta el "
             "servicio de IA que indexa: hasta que exista, la acción responde que el servicio no está disponible.",
        endpoints=["POST /api/v1/diccionario/{id}/ia", "DELETE /api/v1/diccionario/{id}/ia"],
    ),
]
