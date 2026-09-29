"""Módulo 6 — Fase 4: materialidad, riesgos y muestreo (incluye los dos puntos de IA)."""

_PRE_FORM = "El usuario es miembro del proyecto y la sub-fase no está aprobada."

CASOS = [
    dict(
        id="materialidad",
        nombre="Calcular la materialidad",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Determinar la materialidad global y la de desempeño (NIA 320), que orientan el muestreo y la "
                  "evaluación de incorrecciones.",
        resumen=(
            "El miembro ingresa el punto de referencia, el valor base, el rango y los porcentajes. El sistema calcula los "
            "valores en pantalla y al guardar; el redondeo lo define el auditor como criterio profesional."
        ),
        rf=["RF-08"], hu=["HU-13"], figuras=["29"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 4.1 Cálculo de materialidad."),
            ("S", "El sistema muestra el formulario en dos bloques (Figura 29): Materialidad global (empresa de interés "
                  "público o listada en bolsa, punto de referencia, valor base, rango mínimo y máximo, porcentaje "
                  "seleccionado y redondeo) y Materialidad de desempeño (porcentaje y redondeo), además del bloque de "
                  "archivos «Estados financieros»."),
            ("A", "El miembro indica si la empresa es de interés público e ingresa el punto de referencia, el valor base, "
                  "el rango y el porcentaje seleccionado."),
            ("S", "El sistema calcula en pantalla el valor de la materialidad (valor base × porcentaje seleccionado) y el "
                  "criterio mínimo y máximo del rango."),
            ("A", "El miembro ingresa el valor redondeado según su criterio profesional."),
            ("S", "El sistema muestra la diferencia entre el valor redondeado y el calculado."),
            ("A", "El miembro ingresa el porcentaje de desempeño y su redondeo."),
            ("S", "El sistema calcula la materialidad de desempeño sobre la materialidad global redondeada."),
            ("A", "El miembro presiona «Guardar»."),
            ("S", "El sistema recalcula los valores, los guarda y muestra «Guardado»."),
        ],
        alternos=[
            ("3a", "Un valor es negativo o un porcentaje supera el 100 %: «No puede ser negativo» o «Máximo 100 %». "
                   "Regresa al paso 3."),
            ("3b", "El máximo del rango es menor que el mínimo: «El máximo del rango no puede ser menor que el mínimo». "
                   "Regresa al paso 3."),
            ("6a", "El valor redondeado queda fuera del rango del criterio: el sistema lo advierte («El valor redondeado "
                   "queda fuera del rango del criterio…») sin impedir el guardado."),
            ("8a", "El porcentaje de desempeño está fuera del rango sugerido (70 % a 80 %): el sistema lo advierte («…Es "
                   "admisible si lo justificas.») sin impedir el guardado."),
            ("10a", "Otra persona guardó la sub-fase al mismo tiempo: FA-5."),
            ("2a", "La sub-fase está aprobada: FA-6."),
            ("2b", "El miembro sube el Excel de estados financieros o del cálculo completo ({cu:gestionar-archivos})."),
        ],
        postcondiciones=[
            "La materialidad global y la de desempeño quedan registradas.",
            "Sirven de referencia para el muestreo ({cu:muestreo}) y para el borrador del MPA ({cu:mpa-borrador}).",
        ],
        endpoints=["GET /api/v1/fases/{id}/materialidad", "PUT /api/v1/fases/{id}/materialidad"],
    ),
    dict(
        id="riesgos",
        nombre="Gestionar la matriz de riesgos y el mapa de calor",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Identificar, valorar y dar seguimiento a los riesgos de auditoría.",
        resumen=(
            "El miembro agrega, edita y elimina riesgos con su impacto y probabilidad, y valora el riesgo de control. "
            "El sistema calcula la puntuación de cada riesgo, deriva el riesgo inherente y el de incorrección material, "
            "sugiere el riesgo de detección aceptable y mantiene actualizado el mapa de calor de 5 × 5."
        ),
        rf=["RF-09"], hu=["HU-12"], figuras=["30"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 4.3 Evaluación de riesgos."),
            ("S", "El sistema muestra la matriz de riesgos y el mapa de calor (Figura 30)."),
            ("A", "El miembro presiona «Agregar riesgo» e ingresa la descripción, la categoría, el manejo (Mitigar, "
                  "Aceptar, Transferir o Evitar), el impacto y la probabilidad (de 1 a 5), la estrategia de control, la "
                  "referencia normativa —una NIA, un marco de control como COSO o una norma sectorial— y comentarios."),
            ("S", "El sistema muestra una vista previa de la puntuación (impacto × probabilidad) y su banda."),
            ("A", "El miembro confirma."),
            ("S", "El sistema registra el riesgo, calcula su puntuación y actualiza la matriz y el mapa de calor, que "
                  "muestra la cantidad de riesgos por celda con las bandas Bajo (1 a 5), Moderado (6 a 12) y Alto (15 a "
                  "25)."),
        ],
        alternos=[
            ("2a", "No hay riesgos registrados: «Todavía no se registró ningún riesgo» y el mapa vacío."),
            ("2b", "La sub-fase está aprobada: FA-6."),
            ("3a", "Falta la descripción: «Describe el riesgo». Regresa al paso 3."),
            ("3b", "El miembro solicita sugerencias a la IA ({cu:ia-riesgos})."),
            ("5a", "Editar: el miembro presiona «Editar» en un riesgo, modifica sus datos y guarda; el sistema recalcula la "
                   "puntuación y el mapa."),
            ("5b", "Eliminar: el miembro presiona «Eliminar» y confirma; el sistema elimina el riesgo y actualiza el "
                   "mapa."),
            ("3c", "El miembro valora el riesgo de control; el sistema deriva el riesgo de incorrección material "
                   "(inherente × control) y propone el riesgo de detección aceptable, que el miembro puede ajustar."),
            ("6a", "Un riesgo sin impacto o sin probabilidad aparece «Sin evaluar» y no se cuenta en el mapa; tampoco "
                   "tiene riesgo inherente, así que no se deriva el de incorrección material."),
        ],
        postcondiciones=[
            "La matriz y el mapa de calor quedan actualizados.",
            "Los riesgos alimentan la sección de valoración de riesgos del borrador del MPA, con su modelo de riesgo "
            "de auditoría.",
            "El riesgo de incorrección material más alto queda disponible como sugerencia para el muestreo (4.2).",
        ],
        endpoints=["GET /api/v1/fases/{id}/riesgos", "POST /api/v1/fases/{id}/riesgos",
                   "GET /api/v1/fases/{id}/riesgos/mapa-calor", "PUT /api/v1/riesgos/{id}",
                   "DELETE /api/v1/riesgos/{id}"],
    ),
    dict(
        id="ia-riesgos",
        nombre="Obtener sugerencias de riesgos con IA",
        actores=["Miembro del proyecto", "Servicio de IA"],
        tipo="Primario",
        proposito="Apoyar la identificación de riesgos con sugerencias fundamentadas en las NIA, sin reemplazar el juicio "
                  "del estudiante (candado pedagógico).",
        resumen=(
            "El miembro solicita sugerencias. El sistema reúne el contexto del proyecto, enmascara los datos sensibles y "
            "consulta al servicio de IA, que recupera fragmentos de las NIA por similitud y consulta a Gemini. El "
            "sistema registra la consulta y presenta los riesgos propuestos; solo los que el miembro acepta se guardan, "
            "marcados como sugeridos por IA."
        ),
        rf=["RF-13"], hu=["HU-11"], figuras=["30"], rnf=["RNF-02", "RNF-06", "RNF-07"],
        estado="Implementado",
        precondiciones=[
            _PRE_FORM,
            "El servicio de IA está disponible y las NIA están indexadas ({cu:indexar-nia}).",
        ],
        normal=[
            ("A", "En la matriz de riesgos, el miembro presiona «Sugerencias IA»."),
            ("S", "El sistema reúne el contexto: el perfil de la entidad (sub-fases 1.1 y 1.2) y el contenido de los "
                  "cuestionarios de control interno (sub-fase 3.1)."),
            ("S", "El sistema enmascara los datos sensibles del contexto ({cu:enmascarar})."),
            ("S", "El sistema envía la solicitud al servicio de IA."),
            ("S", "El Servicio de IA recupera los fragmentos de las NIA más relevantes por similitud semántica, arma la "
                  "consulta y la envía a Gemini, que devuelve riesgos con descripción, categoría, impacto, probabilidad, "
                  "referencia NIA y justificación."),
            ("S", "El sistema registra la consulta y la respuesta en el registro de consultas a la IA, revierte el "
                  "enmascarado y muestra las sugerencias con la marca «IA» y su referencia normativa, sin guardarlas "
                  "todavía."),
            ("A", "El miembro revisa cada sugerencia: la acepta tal cual, la edita antes de aceptarla o la descarta."),
            ("S", "El sistema registra en la matriz solo los riesgos aceptados, con la marca de procedencia «sugerido por "
                  "IA», y actualiza el mapa de calor."),
        ],
        alternos=[
            ("4a", "El servicio de IA no responde o supera el tiempo de espera: el sistema informa que la asistencia no "
                   "está disponible y el miembro continúa registrando los riesgos manualmente ({cu:riesgos})."),
            ("6a", "La IA no devuelve sugerencias: el sistema lo informa."),
            ("7a", "El miembro descarta todas las sugerencias: no se registra ningún riesgo."),
        ],
        postcondiciones=[
            "Los riesgos aceptados quedan en la matriz con la marca de IA, que se conserva aunque luego se editen "
            "(trazabilidad pedagógica).",
            "La consulta queda registrada para la auditoría académica.",
            "La IA no guarda nada sin la confirmación del usuario.",
        ],
        extiende=["riesgos"],
        incluye=["enmascarar"],
        nota="Implementado el 2026-09-28 con un modelo local (Ollama, llama3.1:8b) para la demostración; el proveedor "
             "es intercambiable por Gemini sin cambios en el backend. La consulta devuelve las sugerencias sin "
             "guardarlas; la aceptada entra por el alta normal del riesgo con la marca de procedencia. Una cita a una "
             "norma que no estaba entre los fragmentos recuperados se descarta.",
        endpoints=["POST /api/v1/fases/{id}/riesgos/sugerencias-ia", "POST /api/v1/fases/{id}/riesgos"],
    ),
    dict(
        id="cargar-poblacion",
        nombre="Cargar la población de muestreo",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Importar al sistema la población (por ejemplo, las cuentas por cobrar) sobre la que se hará el "
                  "muestreo.",
        resumen=(
            "El miembro sube el Excel de la población. El sistema muestra una vista previa para que el miembro indique la "
            "fila de cabecera y las columnas, importa los registros, guarda el archivo original como evidencia y calcula "
            "los totales."
        ),
        rf=["RF-08"], hu=["HU-14"], figuras=["32", "32b"],
        estado="Implementado",
        precondiciones=[_PRE_FORM],
        normal=[
            ("A", "El miembro abre la sub-fase 4.2 Muestreo de auditoría."),
            ("S", "El sistema muestra el paso «Población» del asistente Población → Configuración → Resultado "
                  "(Figura 32)."),
            ("A", "El miembro presiona «Cargar población (.xlsx)» y selecciona el archivo."),
            ("S", "El sistema muestra una vista previa de las primeras filas, sin guardar nada, y propone la fila de "
                  "cabecera."),
            ("A", "El miembro indica la fila de cabecera, el nombre de la población y las columnas de número de registro, "
                  "código, cliente y saldo."),
            ("A", "El miembro presiona «Importar población»."),
            ("S", "El sistema lee los registros desde la fila siguiente a la cabecera, omite las filas vacías, valida los "
                  "valores numéricos, guarda la población y el archivo original como evidencia, y muestra «Población "
                  "cargada. N registros importados»."),
            ("S", "El sistema muestra el resumen (población, cantidad de registros y monto total) y la tabla de elementos "
                  "(Figura 32b)."),
        ],
        alternos=[
            ("3a", "El archivo no es un Excel .xlsx: «El archivo debe ser un Excel .xlsx.». Regresa al paso 3."),
            ("3b", "Ya existe una población cargada: el botón dice «Reemplazar población» y el sistema advierte «Cargar un "
                   "archivo nuevo reemplaza la población actual, las partidas específicas y la muestra ya calculada.»."),
            ("5a", "Dos campos apuntan a la misma columna: «Cada campo tiene que apuntar a una columna distinta.». Regresa "
                   "al paso 5."),
            ("7a", "Una fila tiene un valor no numérico en el número de registro o en el saldo: «Fila N del Excel: la "
                   "columna de saldo no es numérica…». Regresa al paso 5."),
            ("7b", "No quedan filas válidas: «El archivo no contiene filas de datos válidas». Regresa al paso 3."),
            ("2a", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=[
            "La población queda importada, con su cantidad de registros y su monto total.",
            "El archivo original queda guardado como evidencia; una configuración o muestra anterior se reinicia.",
        ],
        endpoints=["POST /api/v1/fases/{id}/muestreo/poblacion/vista-previa",
                   "POST /api/v1/fases/{id}/muestreo/poblacion", "GET /api/v1/fases/{id}/muestreo/poblacion"],
    ),
    dict(
        id="partidas",
        nombre="Seleccionar partidas específicas",
        actores=["Miembro del proyecto"],
        tipo="Primario",
        proposito="Identificar los elementos que, por su monto o su naturaleza, se examinan al 100 % fuera de la "
                  "selección aleatoria.",
        resumen="El miembro marca en la tabla de la población los elementos que serán partidas específicas y guarda la "
                "selección.",
        rf=[], hu=["HU-14", "HU-15"], figuras=["32b"],
        estado="Implementado",
        precondiciones=[_PRE_FORM, "La población ya está cargada ({cu:cargar-poblacion})."],
        normal=[
            ("A", "En el paso «Población», el miembro recorre la tabla paginada de elementos."),
            ("S", "El sistema muestra cada elemento con número de registro, código, cliente, saldo y una casilla de "
                  "selección (Figura 32b)."),
            ("A", "El miembro marca los elementos que serán partidas específicas y presiona «Guardar selección»."),
            ("S", "El sistema reemplaza el conjunto de partidas específicas por el marcado y confirma el guardado."),
        ],
        alternos=[
            ("3a", "El miembro desmarca todos los elementos: la población queda sin partidas específicas."),
            ("3b", "El miembro pide apoyo a la IA para identificar candidatos ({cu:ia-candidatos})."),
            ("2a", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=["Las partidas específicas quedan definidas; se consideran al ejecutar, o volver a ejecutar, el "
                         "muestreo ({cu:muestreo})."],
        endpoints=["POST /api/v1/fases/{id}/muestreo/partidas-especificas"],
    ),
    dict(
        id="ia-candidatos",
        nombre="Identificar candidatos a partidas específicas con IA",
        actores=["Miembro del proyecto", "Servicio de IA"],
        tipo="Primario",
        proposito="Apoyar la identificación de partidas específicas señalando saldos anómalos o muy grandes, sin "
                  "decidir por el usuario.",
        resumen=(
            "El miembro solicita candidatos. El sistema envía a la IA los elementos de la población enmascarados junto "
            "con la materialidad; la IA devuelve los candidatos con su motivo y el miembro decide cuáles marca como "
            "partida específica."
        ),
        rf=["RF-13"], hu=["HU-14"], figuras=["32b"], rnf=["RNF-02", "RNF-07"],
        estado="Por implementar",
        precondiciones=[_PRE_FORM, "La población ya está cargada y el servicio de IA está disponible."],
        normal=[
            ("A", "En el paso «Población», el miembro presiona «Candidatos IA»."),
            ("S", "El sistema prepara los elementos de la población (número de fila, código, cliente y saldo) y la "
                  "materialidad de la sub-fase 4.1."),
            ("S", "El sistema enmascara los códigos y nombres de clientes ({cu:enmascarar})."),
            ("S", "El sistema envía la solicitud al servicio de IA."),
            ("S", "El Servicio de IA analiza los saldos y devuelve los candidatos a partida específica, cada uno con su "
                  "motivo."),
            ("S", "El sistema registra la consulta, revierte el enmascarado y resalta los candidatos en la tabla con la "
                  "marca «IA» y su motivo."),
            ("A", "El miembro decide cuáles marca como partida específica y guarda la selección ({cu:partidas})."),
            ("S", "El sistema guarda la selección; la marca de candidato IA (procedencia) y la selección del usuario "
                  "(decisión) se registran por separado."),
        ],
        alternos=[
            ("4a", "El servicio de IA no está disponible: el sistema lo informa y el miembro selecciona las partidas "
                   "manualmente."),
            ("7a", "El miembro no acepta ningún candidato: la selección no cambia."),
        ],
        postcondiciones=[
            "Los candidatos quedan marcados como sugeridos por IA.",
            "La selección de partidas específicas refleja solo la decisión del usuario.",
        ],
        extiende=["partidas"],
        incluye=["enmascarar"],
        nota="La interfaz ya muestra el botón «Candidatos IA», deshabilitado hasta que se implemente este caso de uso.",
        endpoints=[],
        endpoints_planeados=["POST /api/v1/fases/{id}/muestreo/candidatos-ia"],
    ),
    dict(
        id="muestreo",
        nombre="Configurar, ejecutar y confirmar el muestreo",
        actores=["Miembro del proyecto"],
        tipo="Primario, esencial",
        proposito="Obtener la muestra de auditoría por unidad monetaria mediante selección sistemática por intervalo.",
        resumen=(
            "El miembro completa el cuestionario de configuración y ejecuta el muestreo. El sistema calcula el intervalo "
            "y el tamaño de la muestra, selecciona los elementos a partir de un inicio aleatorio y presenta el resultado, "
            "que el miembro confirma."
        ),
        rf=["RF-08"], hu=["HU-15"], figuras=["33", "34"],
        estado="Implementado",
        precondiciones=[_PRE_FORM, "La población ya está cargada ({cu:cargar-poblacion})."],
        normal=[
            ("A", "El miembro pasa al paso «Configuración»."),
            ("S", "El sistema muestra el formulario con el valor monetario de la población, la materialidad de ejecución "
                  "(de referencia, la sub-fase 4.1), el factor de confianza, el riesgo de incorrección material (Alto, "
                  "Moderado o Bajo), las desviaciones esperadas, las reducciones de riesgo y la justificación "
                  "(Figura 33)."),
            ("A", "El miembro completa los datos y presiona «Ejecutar muestreo»."),
            ("S", "El sistema guarda la configuración, calcula el intervalo (materialidad de ejecución ÷ factor de "
                  "confianza) y el tamaño de la muestra ((valor monetario − partidas específicas) ÷ intervalo, redondeado "
                  "hacia arriba), elige un punto de inicio aleatorio, selecciona los elementos que caen en cada intervalo "
                  "sobre el saldo acumulado, agrega las partidas específicas y muestra «Muestreo ejecutado. Se "
                  "seleccionaron N elementos.»."),
            ("S", "El sistema presenta el paso «Resultado» con los totales (elementos, partidas específicas, aleatorios y "
                  "monto) y la tabla de elementos, cada uno etiquetado como Partida específica o Aleatorio (Figura 34)."),
            ("A", "El miembro revisa el resultado y presiona «Confirmar muestra»."),
            ("S", "El sistema valida que exista un resultado y confirma la muestra, recordando que el envío a revisión se "
                  "hace aparte («No envía la fase a revisión: eso se hace con «Marcar preparada», arriba.»)."),
        ],
        alternos=[
            ("2a", "No hay población cargada: el sistema advierte «Primero hay que cargar la población…» y "
                   "«Ejecutar muestreo» aparece deshabilitado."),
            ("3a", "El miembro presiona «Guardar» sin ejecutar: el sistema guarda la configuración y descarta una muestra "
                   "anterior."),
            ("4a", "Faltan datos o son inválidos: «Falta definir la materialidad de ejecución antes de ejecutar el "
                   "muestreo.», «Falta definir el factor de confianza…», «Falta definir el valor monetario de la "
                   "población…», «El factor de confianza debe ser mayor a cero.». Regresa al paso 3."),
            ("6a", "«Volver a ejecutar»: el sistema hace una nueva selección aleatoria que reemplaza la anterior; las "
                   "partidas específicas se mantienen."),
            ("2b", "La sub-fase está aprobada: FA-6."),
        ],
        postcondiciones=[
            "El intervalo y el tamaño de la muestra quedan calculados.",
            "La muestra seleccionada queda registrada; la sub-fase se envía a revisión con {cu:enviar-revision}.",
        ],
        endpoints=["GET /api/v1/fases/{id}/muestreo", "PUT /api/v1/fases/{id}/muestreo",
                   "POST /api/v1/fases/{id}/muestreo/ejecutar", "GET /api/v1/fases/{id}/muestreo/resultado",
                   "POST /api/v1/fases/{id}/muestreo/confirmar"],
    ),
    dict(
        id="enmascarar",
        nombre="Enmascarar datos sensibles",
        actores=[],
        tipo="Secundario (incluido)",
        proposito="Proteger la confidencialidad: ningún nombre de persona ni razón social real sale del sistema hacia "
                  "la IA.",
        resumen=(
            "Antes de consultar a la IA, el sistema reemplaza los datos sensibles por marcadores estables y, al recibir "
            "la respuesta, restituye los valores reales. La correspondencia solo existe en memoria durante la solicitud."
        ),
        rf=[], hu=["HU-14"], figuras=[], rnf=["RNF-07"],
        estado="Implementado",
        precondiciones=["Un caso de uso de IA ({cu:ia-riesgos} o {cu:ia-candidatos}) preparó el contexto de la consulta."],
        normal=[
            ("S", "El sistema identifica los campos sensibles del contexto: la razón social del proyecto, los códigos y "
                  "clientes de la población y los nombres que aparezcan en los textos."),
            ("S", "El sistema reemplaza cada valor por un marcador estable (por ejemplo, CLIENTE_001) y guarda en memoria, "
                  "solo durante la solicitud, la tabla de correspondencias."),
            ("S", "El sistema entrega el contexto enmascarado al caso de uso que lo incluye para enviarlo a la IA."),
            ("S", "Al recibir la respuesta, el sistema reemplaza los marcadores por los valores reales antes de mostrarla "
                  "o guardarla."),
        ],
        alternos=[
            ("4a", "La consulta a la IA falla: la tabla de correspondencias se descarta igualmente al terminar la "
                   "solicitud."),
        ],
        postcondiciones=["El proveedor de IA nunca recibe datos sensibles reales."],
        nota="Decisión de diseño: el enmascarado se hace en el backend Spring Boot, que conoce el modelo de datos y qué "
             "columnas son sensibles, y no en el servicio Python.",
        endpoints=[],
    ),
]
