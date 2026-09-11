"""Diagramas UML actualizados: archivo PlantUML (uml/), título, descripción y cambios frente a la versión de diseño."""

DIAGRAMAS_UML = [
    dict(
        seccion="Diagrama de clases",
        intro=(
            "El modelo de dominio implementado se presenta en seis diagramas, agrupados por paquete funcional, para que "
            "cada uno sea legible impreso. Las clases muestran sus atributos y asociaciones, y las multiplicidades "
            "reflejan las restricciones del esquema de la base de datos. Todas las clases tienen además un identificador "
            "numérico (id : Long), que se omite por brevedad; las clases que aparecen solo con su nombre se detallan en "
            "otro de los diagramas. El estereotipo «version» marca el atributo que el sistema usa para detectar ediciones "
            "concurrentes."
        ),
        figuras=[
            ("clases_1_seguridad_proyectos", "Diagrama de clases (1/6): seguridad, proyectos y equipo"),
            ("clases_2_seguimiento_soporte_ia",
             "Diagrama de clases (2/6): notificaciones, evaluación, trazabilidad, diccionario e IA"),
            ("clases_3_fases_conocimiento", "Diagrama de clases (3/6): sub-fases, flujo de aprobación y fase 1"),
            ("clases_4_alcance_recursos", "Diagrama de clases (4/6): fase 2, alcance, tiempo y recursos"),
            ("clases_5_papeles_mpa", "Diagrama de clases (5/6): papeles de trabajo y MPA"),
            ("clases_6_materialidad_riesgos_muestreo", "Diagrama de clases (6/6): materialidad, muestreo y riesgos"),
        ],
        cambios=[
            "Los identificadores son numéricos secuenciales (Long) en lugar de UUID.",
            "Gerente, Supervisor, Senior y Junior dejaron de ser subclases de Usuario: el rol es un atributo de la "
            "membresía (ProyectoMiembro.rol), porque una misma persona puede tener roles distintos en proyectos "
            "distintos (RBAC dinámico, RF-02).",
            "Se eliminaron Tarea, PerfilEmpresa, CuestionarioCI, Pregunta y Respuesta. El perfil de la entidad se divide "
            "en EntornoExterno y NaturalezaEntidad, y los cuestionarios se registran como Evidencia asociada a un "
            "CicloAuditoria.",
            "Los estados reales son EstadoFase (Preparado, Aprobado y Observado; el valor nulo representa Por iniciar) y "
            "EstadoProyecto (Por iniciar, En proceso, En revisión y Terminado).",
            "Se agregaron las invitaciones, las notificaciones, la evaluación académica, el diccionario normativo, el "
            "tiempo y los recursos, el muestreo (tres clases), el estado del MPA y las dos tablas del módulo de IA.",
            "MatrizRiesgo y RiesgoIdentificado se unificaron en Riesgo, con la puntuación como atributo derivado. Los "
            "cálculos de materialidad y muestreo se resuelven en la capa de servicios (arquitectura en capas), por lo "
            "que las clases del dominio muestran solo atributos.",
        ],
    ),
    dict(
        seccion="Diagrama de secuencia: asistencia de IA con RAG",
        intro=(
            "El diagrama detalla la interacción prevista para {cu:ia-riesgos}: autorización, armado del contexto, "
            "enmascarado de datos sensibles, recuperación semántica de las NIA en pgvector, consulta a Gemini, registro "
            "de la consulta y confirmación humana de cada sugerencia (candado pedagógico), con la degradación elegante "
            "cuando el servicio de IA no responde. Corresponde a una funcionalidad por implementar y se presenta en dos "
            "partes: la consulta y la respuesta con la decisión del usuario."
        ),
        figuras=[("secuencia_ia", "Diagrama de secuencia: asistencia de IA con RAG (por implementar)")],
        cambios=[
            "El orquestador de IA pasa a un microservicio Python (FastAPI y LangChain), único escritor de la tabla "
            "nia_fragmento, con el que el backend se comunica por HTTP interno.",
            "Se agrega la recuperación semántica sobre pgvector; en la versión anterior, la «recuperación de contexto» "
            "solo consultaba datos de la fase.",
            "Los servicios son los diseñados en la API (POST /fases/{id}/riesgos/sugerencias-ia y POST "
            "/fases/{id}/muestreo/candidatos-ia) en lugar de un servicio genérico.",
            "Cada consulta se registra en rag_consulta_log y las sugerencias se guardan solo después de la confirmación "
            "del usuario, marcadas como sugeridas por IA.",
            "El modelo se configura por variable de entorno (GEMINI_MODEL, generación 3.x) en lugar de fijar "
            "gemini-1.5-flash, y se modela la degradación elegante cuando la IA no está disponible.",
        ],
    ),
    dict(
        seccion="Diagramas de secuencia: generación y cierre del MPA",
        intro=(
            "Los diagramas detallan {cu:mpa-borrador} y {cu:mpa-final} tal como están implementados: la recolección de "
            "los datos por código de sub-fase y la construcción del documento Word por código, por un lado, y la subida "
            "de la versión final, que se registra como evidencia y marca el MPA como bloqueado, por el otro."
        ),
        figuras=[
            ("secuencia_mpa_borrador", "Diagrama de secuencia: generación del borrador del MPA"),
            ("secuencia_mpa_final", "Diagrama de secuencia: subida de la versión final del MPA"),
        ],
        cambios=[
            "No existe una plantilla Word: el documento se construye por código con Apache POI, sección por sección, y "
            "marca como pendientes las secciones sin datos.",
            "Ya no se consultan preguntas y respuestas de cuestionarios (cada cuestionario es un archivo) ni resultados de "
            "la IA.",
            "Las imágenes de los flujogramas no se descargan ni se incrustan: se listan como anexo con su ciclo, para "
            "adjuntarlas al documento final.",
            "El servicio es GET /api/v1/fases/{id}/mpa/borrador y el borrador se genera en cada solicitud, sin "
            "guardarse.",
            "Se agrega la subida de la versión final, que antes no figuraba.",
        ],
    ),
    dict(
        seccion="Diagrama de despliegue",
        intro=(
            "El diagrama presenta la infraestructura objetivo en Google Cloud Platform: el backend y el servicio de IA "
            "como servicios de Cloud Run, la base de datos PostgreSQL con pgvector en Cloud SQL, el almacenamiento de "
            "archivos en Cloud Storage y el modelo Gemini como servicio externo. A septiembre de 2026 están implementadas "
            "la imagen Docker del backend y la integración continua en GitHub Actions; el despliegue "
            "en GCP depende de la cuenta del proyecto, el servicio de IA se construye en el último sprint y, en "
            "desarrollo, el backend guarda los archivos en disco local en lugar de Cloud Storage."
        ),
        figuras=[("despliegue", "Diagrama de despliegue: infraestructura objetivo del sistema")],
        cambios=[
            "Se agrega el servicio de IA (Python) como segundo servicio de Cloud Run, accesible solo desde el backend.",
            "La base de datos es PostgreSQL 18 con la extensión pgvector en Cloud SQL (se descarta MySQL), compartida por "
            "ambos servicios con un único servicio escritor por tabla.",
            "El frontend es una aplicación de una sola página en Vue 3, y Gemini se consume por su API con el modelo "
            "configurable.",
            "Se incorpora la integración continua en GitHub Actions, que ejecuta las pruebas del backend y construye su "
            "imagen Docker; el despliegue en GCP queda pendiente de la cuenta del proyecto.",
        ],
    ),
]
