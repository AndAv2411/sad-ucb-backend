# Material de la tesis: escenarios de casos de uso y diagramas UML

Fuentes regenerables del documento **«Escenarios de casos de uso y diagramas UML actualizados»**, entregable de la
Actividad 2 del informe de avance de Taller de Grado II («entrega del diseño de interfaces junto con el escenario de
casos de uso»). El diseño de interfaces (maquetado, Figuras 13–34) vive aparte, en el canvas publicado «Mockups SAD-UCB».

## Dos versiones

- **Resumida — la que va en la tesis** (`generar_resumen.py` + `datos/resumen.py`):
  - describe el sistema completo en presente, sin marcas de "por implementar";
  - 15 casos de uso generales (4 propios del Administrador del sistema), todos con su escenario compacto; el de la asistencia de IA detalla el enmascaramiento de datos sensibles;
  - 7 figuras que reemplazan las del documento de tesis: casos de uso (Fig. 7), el modelo de dominio en tres vistas con atributos y enumeraciones (Fig. 9), secuencia de IA/RAG (Fig. 5), secuencia del MPA (Fig. 6) y despliegue (Fig. 8).

  Los diagramas están en `uml/resumen_*.puml` y `uml/despliegue.puml`; el de casos de uso se genera desde los datos. Con
  el motor smetana, su distribución depende del orden de declaración: `ORDEN_ACTORES`, `ORDEN_DIAGRAMA` y la dirección
  de cada generalización en `datos/resumen.py` están elegidos para que no se crucen las líneas. Si se agrega un caso de
  uso, hay que sumarlo a `ORDEN_DIAGRAMA` (el generador lo valida) y revisar la imagen.
- **Detallada — referencia** (`generar.py`, ~81 páginas): 41 casos de uso con escenario completo, diagramas por módulo, 6 diagramas de clases completos y anexos de trazabilidad y de cobertura de la API. Sirve de apoyo para la defensa; es demasiado extensa para el documento.

Se regeneran igual (ver abajo), cambiando `generar.py` por `generar_resumen.py`.

## Contenido

| Ruta | Qué es |
|---|---|
| `datos/actores.py` | Actores, generalizaciones, módulos y flujos alternos comunes (FA-1..FA-6) |
| `datos/m1_…py` a `datos/m7_…py` | Los casos de uso, uno por diccionario, agrupados por módulo |
| `datos/__init__.py` | Agrega los módulos, asigna los códigos CU-01..CU-NN en orden y valida referencias |
| `datos/trazabilidad.py` | RF-01..RF-13 y HU-01..HU-23 del documento de tesis → CU, y lo que queda fuera del catálogo |
| `datos/textos.py`, `datos/diagramas.py` | Prosa del documento y metadatos de los diagramas UML actualizados |
| `uml/*.puml` | Diagramas escritos a mano: clases (3), secuencia IA/RAG, secuencia MPA, despliegue, C4 nivel 4 |
| `uml/c4_nivel4_*.puml` | C4 nivel 4 (código): «Motor de revisión» y «Seguridad». Cada paquete es un componente del nivel 3 y cada flecha que cruza el borde corresponde a una relación declarada en `c4/workspace.dsl`: si se cambia una, hay que cambiar la otra. Dibujar el de Seguridad fue lo que destapó que al nivel 3 le faltaba la relación `seguridad -> repositorios` |
| `figura_propuesta.py` | Figura 2 de la tesis («Propuesta de solución»), con Pillow y la fuente Calibri de Windows; sale en `build/figuras/` |
| `c4/workspace.dsl` | Modelo C4 en Structurizr DSL, niveles 1 a 3 (Figuras 12 a 14 de la tesis). El nivel 4 (código) son los `uml/c4_nivel4_*.puml`, que hacen zoom sobre un componente del nivel 3 cada uno; Structurizr no tiene vista para ese nivel, y el propio C4 lo marca como opcional y desaconseja mantenerlo a mano. Es la versión que va al documento: se abre con Structurizr Lite (`docker run --rm -p 8080:8080 -v "RUTA/docs/tesis/c4:/usr/local/structurizr" structurizr/structurizr-lite`) y se exporta el PNG desde el navegador |
| `generar.py` | Genera los diagramas de casos de uso, renderiza todo con PlantUML y arma el `.docx` |

Los códigos CU **no se escriben a mano**: se asignan por orden de aparición. En los textos, un caso de uso se cita como
`{cu:id}` (por ejemplo `{cu:mpa-borrador}`) y el generador lo reemplaza por su código. Así se puede insertar un caso
de uso nuevo sin romper ninguna referencia.

## Regenerar el documento

Requisitos: Python 3.11+, Java 21 y [PlantUML](https://plantuml.com) 1.2026.x (el motor `smetana`, incluido en el
jar, evita depender de Graphviz).

```bash
python -m venv .venv
.venv/Scripts/python -m pip install python-docx          # en Linux/macOS: .venv/bin/python
curl -L -o plantuml.jar https://repo1.maven.org/maven2/net/sourceforge/plantuml/plantuml/1.2026.8/plantuml-1.2026.8.jar
.venv/Scripts/python docs/tesis/generar.py --plantuml plantuml.jar --salida SAD-UCB_Escenarios_y_UML.docx
```

El generador falla si hay referencias rotas en los datos, y avisa si algún servicio de la API no está cubierto por un
caso de uso (lo detecta leyendo los `*Controller.java`) o si se cita una figura que no existe en el maquetado.
`build/` contiene los `.puml` generados y los `.png`; no hace falta versionarla.

## Al implementar la IA (sprint final)

La gestión de la base normativa desde el diccionario ya tiene backend e interfaz (migración V17, 11 de septiembre de
2026); falta el servicio Python que indexa. Cuando exista, actualizar `datos/m2_admin.py` (CU de la base normativa) y
`datos/m6_fase4.py` (CU de sugerencias de riesgos, de candidatos a partidas específicas y de enmascarado): cambiar
`estado` a `"Implementado"`, mover `endpoints_planeados` a `endpoints` y ajustar los pasos a la interfaz final.
Revisar también `uml/secuencia_ia.puml` y `uml/despliegue.puml`, y regenerar.
