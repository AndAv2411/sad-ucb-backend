workspace "SAD-UCB" "Plataforma web de gestión de la planificación de auditoría financiera con asistencia de IA basada en RAG, para la Carrera de Contaduría Pública de la UCB" {

    model {
        operativo = person "Operativo (preparador)" "Senior o Junior del equipo: registra el contenido de las sub-fases, sube las evidencias y solicita sugerencias de la IA."
        revisor = person "Revisor" "Gerente o Supervisor, habitualmente el docente: aprueba u observa las sub-fases enviadas a revisión y califica al equipo."
        administrador = person "Administrador del sistema" "Administra las cuentas, el diccionario normativo y la base de conocimientos de la IA, y supervisa todos los proyectos."

        gemini = softwareSystem "API de Gemini" "Modelo de lenguaje que genera las sugerencias a partir del contexto enmascarado y de la normativa recuperada." "Externo"

        sad = softwareSystem "SAD-UCB" "Plataforma web que digitaliza la planificación de auditorías financieras y asiste al usuario bajo los estándares de las Normas Internacionales de Auditoría." {
            spa = container "Aplicación web" "Sub-fases, matriz de riesgos, muestreo, diccionario y paneles de revisión." "Vue 3 · Firebase Hosting" "Navegador"

            api = container "API del sistema" "Reglas de negocio, roles por proyecto, cálculos, borrador del MPA y enmascaramiento de los datos sensibles." "Spring Boot 4.1 · Cloud Run" {
                ctrl = component "Controladores REST" "Reciben las peticiones, validan los datos y las enrutan al servicio correspondiente." "Spring MVC"
                seguridad = component "Seguridad" "Autentica al usuario y verifica su rol de sistema y su rol por proyecto." "Spring Security · JWT"
                papeles = component "Papeles de trabajo" "Formularios de las fases 1 y 2, materialidad, riesgos, muestreo, hallazgos y evidencias." "Servicios"
                proyectos = component "Proyectos y equipo" "Encargos, invitaciones, membresías con su rol y evaluación del equipo." "Servicios"
                revision = component "Motor de revisión" "Estados de las 11 sub-fases, historial, bloqueo del contenido aprobado y notificaciones." "Servicios"
                diccionario = component "Diccionario" "Recursos del diccionario y selección de los documentos de la base de conocimientos de la IA." "Servicios"
                generadorMpa = component "Generador del MPA" "Compila el borrador del MPA en Word a partir de los datos de las sub-fases." "Apache POI"
                bitacora = component "Bitácora de trazabilidad" "Registra de forma inmutable las transiciones de las sub-fases y la eliminación de proyectos." "Spring AOP"
                clienteIa = component "Cliente de IA" "Enmascara los datos sensibles, invoca al servicio de IA y restituye los valores reales." "RestClient"
                almacenamiento = component "Almacenamiento" "Guarda y entrega los archivos mediante URL firmadas." "StorageService"
                repositorios = component "Repositorios" "Centralizan el acceso a la base de datos." "Spring Data JPA"
            }

            servicioIa = container "Servicio de IA" "Indexa la base de conocimientos y arma las consultas RAG. Solo el backend puede invocarlo." "Python · FastAPI · LangChain · Cloud Run"
            baseDatos = container "Base de datos" "Usuarios, proyectos, papeles de trabajo, bitácora de trazabilidad y fragmentos vectoriales." "PostgreSQL 18 + pgvector · Cloud SQL" "Base de datos"
            archivos = container "Almacenamiento de archivos" "Evidencias de las sub-fases, documentos del diccionario y versión final del MPA." "Cloud Storage" "Base de datos"
        }

        # Nivel 1: contexto
        operativo -> sad "Registra papeles de trabajo y solicita sugerencias"
        revisor -> sad "Aprueba u observa las sub-fases"
        administrador -> sad "Administra cuentas, diccionario y base de conocimientos"
        sad -> gemini "Consulta con el contexto enmascarado" "HTTPS · JSON"

        # Nivel 2: contenedores
        operativo -> spa "Usa" "HTTPS"
        revisor -> spa "Usa" "HTTPS"
        administrador -> spa "Usa" "HTTPS"
        spa -> api "Llama a la API REST" "HTTPS · JSON · JWT"
        api -> baseDatos "Lee y escribe" "JDBC"
        api -> archivos "Guarda y entrega archivos" "URL firmadas"
        api -> servicioIa "Envía el contexto enmascarado" "HTTP interno · JSON"
        servicioIa -> baseDatos "Busca fragmentos por similitud" "SQL · pgvector"
        servicioIa -> gemini "Consulta" "HTTPS"

        # Nivel 3: componentes de la API
        spa -> ctrl "Peticiones" "HTTPS · JSON"
        ctrl -> seguridad "Verifica permisos"
        # Faltaba (2026-09-28, al dibujar el nivel 4 de este componente): el filtro de JWT carga al usuario y
        # consulta si el token está revocado, y ProyectoSecurity resuelve el rol de la membresía y a qué
        # proyecto pertenece cada recurso. Sin esta relación, el nivel 3 mostraba un componente que consulta
        # la base sin ninguna arista hacia ella.
        seguridad -> repositorios "Lee usuarios, tokens revocados y membresías"
        ctrl -> papeles "Usa"
        ctrl -> proyectos "Usa"
        ctrl -> revision "Usa"
        ctrl -> diccionario "Usa"
        ctrl -> generadorMpa "Usa"
        revision -> bitacora "Registra transiciones"
        papeles -> clienteIa "Pide sugerencias"
        diccionario -> clienteIa "Indexa documentos"
        papeles -> almacenamiento "Usa"
        diccionario -> almacenamiento "Usa"
        papeles -> repositorios "Usa"
        proyectos -> repositorios "Usa"
        revision -> repositorios "Usa"
        generadorMpa -> repositorios "Lee"
        clienteIa -> servicioIa "Consulta" "HTTP · JSON"
        almacenamiento -> archivos "Guarda y entrega" "API de Cloud Storage"
        repositorios -> baseDatos "Lee y escribe" "JDBC"
        bitacora -> baseDatos "Inserta" "JDBC"
    }

    views {
        systemContext sad "Contexto" "Diagrama de contexto: los actores del sistema y la dependencia externa." {
            include *
            autolayout tb 300 300
        }

        container sad "Contenedores" "Diagrama de contenedores: lo que se despliega y cómo se comunica." {
            include *
            autolayout tb 300 300
        }

        component api "Componentes" "Diagrama de componentes de la API del sistema." {
            include *
            autolayout tb 300 250
        }

        styles {
            element "Person" {
                shape Person
                background #1168bd
                color #ffffff
            }
            element "Software System" {
                background #1168bd
                color #ffffff
            }
            element "Externo" {
                background #999999
                color #ffffff
            }
            element "Container" {
                background #438dd5
                color #ffffff
            }
            element "Navegador" {
                shape WebBrowser
            }
            element "Base de datos" {
                shape Cylinder
            }
            element "Component" {
                background #85bbf0
                color #000000
            }
        }
    }
}
