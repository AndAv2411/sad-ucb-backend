"""Textos del documento (redacción impersonal, español neutro, estilo de la tesis)."""

TITULO = "Escenarios de casos de uso y diagramas UML actualizados"
SUBTITULO = "Sistema de Auditoría Digital UCB (SAD-UCB) — estado del sistema a septiembre de 2026"

INTRO = [
    "En esta sección se presentan los escenarios de los casos de uso del sistema SAD-UCB. Cada escenario describe, "
    "paso a paso, la interacción entre un actor y el sistema: qué hace el actor, cómo responde el sistema y qué ocurre "
    "cuando algo se desvía del camino principal. En línea con la norma de presentación de trabajos de grado de la "
    "carrera, según la cual la interfaz es la respuesta del sistema a las interacciones del usuario, cada respuesta del "
    "sistema que presenta una pantalla hace referencia a la figura correspondiente del maquetado (Figuras 13 a 34).",
    "Los escenarios se elaboraron a partir del sistema efectivamente construido —el servicio backend y la aplicación "
    "web— y cubren tanto las funcionalidades implementadas como las planificadas para el último sprint del proyecto, "
    "que corresponden a la asistencia de inteligencia artificial. Estas últimas se identifican con el estado «Por "
    "implementar» y describen el comportamiento acordado en el diseño.",
]

CONVENCIONES = [
    "Cada caso de uso se especifica en formato expandido. El encabezado indica el código y el nombre del caso de uso, "
    "los actores que participan, su tipo, su propósito y un resumen; las referencias cruzadas a los requerimientos "
    "funcionales (RF) y no funcionales (RNF), a las historias de usuario (HU) y a las figuras del maquetado; su estado y "
    "sus precondiciones. El curso normal de los eventos se presenta en dos columnas —acción del actor y respuesta del "
    "sistema— con los pasos numerados en orden. Los cursos alternos se identifican con el número del paso en el que se "
    "originan seguido de una letra (por ejemplo, 4a es una alternativa al paso 4), y las postcondiciones describen el "
    "estado en que queda el sistema.",
    "Los textos entre comillas angulares («…») reproducen los mensajes y los botones tal como aparecen en la interfaz. "
    "Las referencias del tipo FA-n remiten a los flujos alternos comunes, que se aplican a varios casos de uso y se "
    "describen una sola vez.",
]

ACTORES_INTRO = (
    "El sistema combina un rol de sistema, que distingue al Administrador del sistema del resto de los usuarios, con un rol por "
    "proyecto, que cada persona recibe al crear un proyecto o al aceptar una invitación. Por eso una misma persona "
    "puede actuar como operativo en un proyecto y como revisor en otro. La Tabla {t} describe los actores y su "
    "correspondencia con los actores del diseño inicial."
)

FLUJOS_INTRO = (
    "Los flujos alternos de la Tabla {t} se aplican a todos los casos de uso en los que el usuario tiene una sesión "
    "iniciada; los escenarios los citan por su código cuando son relevantes."
)

CATALOGO_INTRO = (
    "La Tabla {t} resume los {n} casos de uso, agrupados en {m} módulos: {impl} están implementados y {pend} "
    "corresponden a la integración de inteligencia artificial prevista para el último sprint."
)

DIAGRAMAS_CU_INTRO = (
    "La Figura {f} presenta la vista general del sistema, con los actores, su jerarquía de generalización y los módulos "
    "funcionales; las figuras siguientes detallan cada módulo con sus casos de uso. Los casos de uso por implementar se "
    "distinguen con el estereotipo «por implementar», y las relaciones «include» y «extend» indican, respectivamente, "
    "un comportamiento que se incorpora siempre y uno opcional."
)

ESCENARIOS_INTRO = "A continuación se especifica el escenario de cada caso de uso, en el orden del catálogo."

UML_INTRO = (
    "Durante la implementación, varias decisiones de diseño se ajustaron junto con la institución beneficiaria, por lo "
    "que los diagramas UML de la etapa de diseño se actualizaron para reflejar el sistema construido. Para cada diagrama "
    "se indica qué representa y qué cambió respecto de su versión anterior."
)

ANEXO_TRAZ_INTRO = (
    "La Tabla {t} relaciona cada requerimiento funcional y cada historia de usuario del documento con los casos de uso "
    "que los atienden, e indica su situación. La Tabla {t2} enumera las funcionalidades que no forman parte del catálogo "
    "y el motivo."
)

ANEXO_API_INTRO = (
    "Para asegurar la trazabilidad entre el análisis y la implementación, la Tabla {t} relaciona cada servicio de la API "
    "REST del sistema con los casos de uso que lo utilizan. Los servicios sin caso de uso asociado se indican con su "
    "motivo."
)
