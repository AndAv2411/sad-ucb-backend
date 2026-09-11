"""Módulo 4 — Revisión de sub-fases (flujo de aprobación)."""

CASOS = [
    dict(
        id="enviar-revision",
        nombre="Enviar una sub-fase a revisión",
        actores=["Operativo"],
        tipo="Primario, esencial",
        proposito="Someter el trabajo de una sub-fase a la revisión del rol revisor.",
        resumen=(
            "El operativo marca la sub-fase como preparada. El sistema la deja En revisión, registra el historial y la "
            "bitácora de trazabilidad, notifica a los revisores y recalcula el estado del proyecto."
        ),
        rf=["RF-11"], hu=["HU-05", "HU-07"], figuras=["21"],
        estado="Implementado",
        precondiciones=[
            "El usuario es operativo (Senior o Junior) del proyecto.",
            "La sub-fase está Por iniciar u Observada.",
        ],
        normal=[
            ("A", "El operativo abre la sub-fase ({cu:indice-fases})."),
            ("S", "El sistema muestra el encabezado de estado de la sub-fase con el botón «Marcar preparada» habilitado "
                  "(Figura 21; el encabezado es común a todas las sub-fases)."),
            ("A", "El operativo, con el contenido terminado, presiona «Marcar preparada»."),
            ("S", "El sistema cambia el estado de la sub-fase a Preparado (En revisión) y registra quién la preparó y "
                  "cuándo."),
            ("S", "El sistema agrega la transición al historial de la sub-fase, registra la acción en la bitácora de "
                  "trazabilidad, notifica a cada revisor del proyecto («La fase {código} - {nombre} fue preparada y espera "
                  "tu revisión.») y recalcula el estado del proyecto."),
            ("S", "El sistema muestra «Preparada. La fase quedó en revisión.»."),
        ],
        alternos=[
            ("2a", "La sub-fase está Observada: el sistema muestra además la observación del revisor («Observación del "
                   "revisor: …») para que el operativo corrija el contenido antes de volver a enviarla."),
            ("2b", "La sub-fase ya está En revisión o Aprobada, o el usuario es revisor: el botón aparece deshabilitado. "
                   "Si está En revisión, el sistema informa «Solo un revisor (gerente o supervisor) puede aprobarla u "
                   "observarla.»."),
            ("4a", "Otra persona cambió el estado mientras tanto: el sistema rechaza la transición («Transición "
                   "inválida») y actualiza el estado mostrado."),
        ],
        postcondiciones=[
            "La sub-fase queda En revisión y visible para los revisores.",
            "El historial, la bitácora de trazabilidad y las notificaciones quedan registrados.",
            "El contenido sigue siendo editable hasta que la sub-fase se apruebe.",
        ],
        endpoints=["POST /api/v1/fases/{id}/preparar"],
    ),
    dict(
        id="revisar-fase",
        nombre="Revisar una sub-fase (aprobar u observar)",
        actores=["Revisor"],
        tipo="Primario, esencial",
        proposito="Ejercer el control de calidad sobre el trabajo del equipo operativo.",
        resumen=(
            "El revisor examina una sub-fase en revisión y la aprueba —estado final que bloquea su contenido— o la "
            "observa con un comentario obligatorio que la devuelve al equipo operativo."
        ),
        rf=["RF-11"], hu=["HU-06", "HU-18", "HU-20"], figuras=["21"],
        estado="Implementado",
        precondiciones=[
            "El usuario es revisor (Gerente o Supervisor) del proyecto.",
            "La sub-fase está En revisión.",
        ],
        normal=[
            ("A", "El revisor abre la sub-fase, normalmente desde la notificación recibida ({cu:notificaciones})."),
            ("S", "El sistema muestra el contenido y el encabezado «En revisión» con los botones «Aprobar» y «Observar» "
                  "habilitados (Figura 21)."),
            ("A", "El revisor examina el contenido y presiona «Aprobar»."),
            ("S", "El sistema cambia el estado a Aprobado, registra quién revisó y cuándo, agrega la transición al "
                  "historial, registra la acción en la bitácora de trazabilidad, notifica a los operativos («La fase "
                  "{código} - {nombre} fue aprobada.») y recalcula el estado del proyecto."),
            ("S", "El sistema muestra «Aprobada. La fase quedó aprobada. Es un estado final.» y bloquea el contenido: "
                  "formularios y archivos pasan a solo lectura («Aprobada el {fecha} — el contenido queda bloqueado…»)."),
        ],
        alternos=[
            ("3a", "Observar: el revisor presiona «Observar». El sistema muestra un diálogo con el comentario obligatorio "
                   "(«…es lo que el equipo operativo va a leer para saber qué corregir.»). El revisor escribe el comentario "
                   "y confirma. El sistema cambia el estado a Observado, guarda el comentario, lo registra en el historial "
                   "y en la bitácora, notifica a los operativos («La fase {código} - {nombre} fue observada: "
                   "{comentario}») y muestra «Observada. Se devolvió la fase al equipo operativo.». El equipo corrige el "
                   "contenido y la vuelve a enviar ({cu:enviar-revision})."),
            ("3b", "El comentario de la observación está vacío: el botón «Observar» del diálogo permanece deshabilitado."),
            ("2a", "La sub-fase no está En revisión o el usuario es operativo: los botones «Aprobar» y «Observar» "
                   "aparecen deshabilitados."),
            ("4a", "Otra persona revisó la sub-fase mientras tanto: el sistema rechaza la transición («Transición "
                   "inválida»)."),
        ],
        postcondiciones=[
            "Si se aprobó: la sub-fase queda Aprobada, sin posibilidad de revertirse, y su contenido bloqueado (FA-6). Si "
            "todas las sub-fases quedan aprobadas, el proyecto pasa a Terminado.",
            "Si se observó: la sub-fase queda Observada, con el comentario visible para el equipo.",
            "La acción queda registrada en el historial y en la bitácora de trazabilidad.",
        ],
        nota="La aprobación de la sub-fase 5.2 equivale a la aprobación del MPA (HU-18): cierra formalmente la "
             "planificación del proyecto.",
        endpoints=["POST /api/v1/fases/{id}/aprobar", "POST /api/v1/fases/{id}/observar"],
    ),
    dict(
        id="historial-fase",
        nombre="Consultar el historial de la sub-fase",
        actores=["Miembro del proyecto"],
        tipo="Secundario",
        proposito="Revisar la secuencia de envíos, aprobaciones y observaciones de una sub-fase.",
        resumen="El miembro abre el historial y el sistema muestra cada transición de estado con su comentario y fecha.",
        rf=[], hu=["HU-07"], figuras=["21"],
        estado="Implementado",
        precondiciones=["El usuario es miembro del proyecto."],
        normal=[
            ("A", "En el encabezado de una sub-fase, el miembro presiona «Ver historial»."),
            ("S", "El sistema muestra las transiciones de la más reciente a la más antigua, con el estado anterior, el "
                  "nuevo, el comentario de las observaciones y la fecha."),
        ],
        alternos=[
            ("2a", "La sub-fase no tiene movimientos: «Todavía no hay movimientos registrados.»."),
        ],
        postcondiciones=["No hay cambios en el sistema (consulta)."],
        endpoints=["GET /api/v1/fases/{id}/historial"],
    ),
]
