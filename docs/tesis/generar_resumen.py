#!/usr/bin/env python3
"""Genera la versión general (resumida) de «Escenarios de casos de uso y diagramas UML» para la tesis.

Casos de uso generales en un solo diagrama, un escenario compacto de cada uno y los diagramas UML actualizados que
reemplazan a los del documento. Datos en datos/resumen.py; reutiliza el armado del documento de generar.py.

Uso:
    python generar_resumen.py --plantuml RUTA/plantuml.jar [--salida RUTA/documento.docx]
"""

import argparse
import re
import shutil
import sys
import textwrap
from pathlib import Path

AQUI = Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))

from generar import ALIAS_ACTOR, GRIS, Documento, _sombrear, renderizar  # noqa: E402
from datos import resumen as R  # noqa: E402

for _n, _caso in enumerate(R.CASOS, start=1):
    _caso["codigo"] = f"CU-{_n:02d}"
POR_ID = {c["id"]: c for c in R.CASOS}


def resolver(texto):
    return re.sub(r"\{cu:([a-z0-9-]+)\}", lambda m: POR_ID[m.group(1)]["codigo"], texto)


def validar():
    problemas = []
    actores = {a for a, _, _ in R.ACTORES}
    for c in R.CASOS:
        for a in c.get("primarios", []) + c.get("secundarios", []):
            if a not in actores:
                problemas.append(f"{c['codigo']}: actor desconocido {a}")
        for e in c.get("extiende", []):
            if e not in POR_ID:
                problemas.append(f"{c['codigo']}: extiende a un CU desconocido {e}")
        textos = [c.get("proposito", ""), c.get("precondicion", ""), c.get("postcondicion", ""),
                  c.get("actores_texto", "")]
        textos += [t for _, t in c.get("normal", [])] + [t for _, t in c.get("alternos", [])]
        for t in textos + [R.ESCENARIOS_INTRO]:
            for ref in re.findall(r"\{cu:([a-z0-9-]+)\}", t):
                if ref not in POR_ID:
                    problemas.append(f"{c['codigo']}: referencia desconocida {ref}")
        if not c.get("normal"):
            problemas.append(f"{c['codigo']}: no tiene escenario")
        pasos = len(c.get("normal", []))
        for ref, _ in c.get("alternos", []):
            if int(re.match(r"\d+", ref).group(0)) > pasos:
                problemas.append(f"{c['codigo']}: el alterno {ref} apunta a un paso inexistente")
        for a in c.get("primarios", []):
            if a not in R.ORDEN_ACTORES:
                problemas.append(f"{c['codigo']}: el actor {a} no está en ORDEN_ACTORES")
    if sorted(R.ORDEN_DIAGRAMA) != sorted(POR_ID):
        problemas.append("ORDEN_DIAGRAMA no tiene exactamente un elemento por caso de uso")
    return problemas


def puml_casos_de_uso():
    """Diagrama general de casos de uso.

    Con smetana la distribución depende del orden de declaración y de las pistas de dirección, y datos/resumen.py fija
    las dos. Los actores humanos quedan apilados en una columna (generalizaciones verticales), cada caso base se escribe
    antes que su extensión para que la asistencia de IA quede a su derecha, y el Servicio de IA se declara después del
    sistema. Así las generalizaciones no cruzan las asociaciones y los «extend» quedan cortos.
    """
    def uc(c):
        return "uc_" + c["id"].replace("-", "_")

    casos = [POR_ID[i] for i in R.ORDEN_DIAGRAMA]
    lineas = ["@startuml", "!pragma layout smetana", "!include estilo.iuml", "left to right direction"]
    for a in R.ORDEN_ACTORES:
        alias, etiqueta = ALIAS_ACTOR[a]
        lineas.append(f'actor "{etiqueta}" as {alias}')
    lineas.append('rectangle "SAD-UCB" {')
    for c in casos:
        etiqueta = c["codigo"] + "\\n" + "\\n".join(textwrap.wrap(c["nombre"], 24))
        lineas.append(f'  usecase "{etiqueta}" as {uc(c)}')
    lineas.append("}")
    externos = []
    for c in casos:
        if c.get("extiende"):
            externos += [s for s in c.get("secundarios", []) if s not in externos]
    for a in externos:
        alias, etiqueta = ALIAS_ACTOR[a]
        lineas.append(f'actor "{etiqueta}" as {alias}')
    for c in casos:
        lineas += [f"{ALIAS_ACTOR[a][0]} --> {uc(c)}" for a in c.get("primarios", [])]
        lineas += [f"{uc(POR_ID[e])} <.. {uc(c)} : <<extend>>" for e in c.get("extiende", [])]
        if c.get("extiende"):
            # Las extensiones llevan su actor secundario; en los casos base se omite para no duplicar líneas.
            lineas += [f"{uc(c)} --> {ALIAS_ACTOR[s][0]}" for s in c.get("secundarios", [])]
    lineas += [f"{ALIAS_ACTOR[h][0]} -{d}-|> {ALIAS_ACTOR[p][0]}" for h, p, d in R.GENERALIZACIONES]
    lineas.append("@enduml")
    return "\n".join(lineas) + "\n"


def tabla_actores(d):
    t = d.nueva_tabla("Actores del sistema", [3.4, 9.2, 3.4])
    t.encabezado(["Actor", "Descripción", "Equivalencia en el diseño inicial"])
    for actor, descripcion, equivalencia in R.ACTORES:
        r = t.fila()
        t.escribir(r.cells[0], actor, negrita=True)
        t.escribir(r.cells[1], descripcion)
        t.escribir(r.cells[2], equivalencia)
    d.nota()


def escenario(d, c):
    t = d.nueva_tabla(f"Escenario del caso de uso {c['codigo']}: {c['nombre']}", [3.0, 5.0, 8.0])

    def campo(etiqueta, texto):
        r = t.fila()
        t.escribir(r.cells[0], etiqueta, negrita=True)
        _sombrear(r.cells[0], GRIS)
        t.escribir(r.cells[1].merge(r.cells[2]), texto)

    if c.get("actores_texto"):
        actores = resolver(c["actores_texto"])
    else:
        actores = ", ".join(c["primarios"])
        if c.get("secundarios"):
            actores += "; " + ", ".join(f"{s} (secundario)" for s in c["secundarios"])
    campo("Actores", actores)
    campo("Propósito", resolver(c["proposito"]))
    campo("Referencias", c["referencias"])
    campo("Precondición", resolver(c["precondicion"]))

    t.fila_completa("Curso normal de los eventos")
    r = t.fila()
    izquierda = r.cells[0].merge(r.cells[1])
    t.escribir(izquierda, "Acción del actor", negrita=True, centrado=True)
    t.escribir(r.cells[2], "Respuesta del sistema", negrita=True, centrado=True)
    _sombrear(izquierda, GRIS)
    _sombrear(r.cells[2], GRIS)
    izquierda = derecha = None
    con_izquierda = con_derecha = False
    for numero, (tipo, texto) in enumerate(c["normal"], start=1):
        linea = f"{numero}. {resolver(texto)}"
        if tipo == "A":
            if izquierda is None or con_derecha:
                r = t.fila()
                izquierda, derecha = r.cells[0].merge(r.cells[1]), r.cells[2]
                con_izquierda = con_derecha = False
            t.escribir(izquierda, linea, nuevo=con_izquierda)
            con_izquierda = True
        else:
            if derecha is None:
                r = t.fila()
                izquierda, derecha = r.cells[0].merge(r.cells[1]), r.cells[2]
                con_izquierda = con_derecha = False
            t.escribir(derecha, linea, nuevo=con_derecha)
            con_derecha = True

    t.fila_completa("Cursos alternos")
    for referencia, texto in sorted(c["alternos"], key=lambda a: (int(re.match(r"\d+", a[0]).group(0)), a[0])):
        r = t.fila()
        t.escribir(r.cells[0].merge(r.cells[2]), resolver(texto), prefijo=f"{referencia}. ")
    t.fila_completa("Postcondición")
    r = t.fila()
    t.escribir(r.cells[0].merge(r.cells[2]), resolver(c["postcondicion"]))
    d.nota()


def construir(pngs, salida):
    d = Documento()
    d.titulo(R.TITULO, 1)
    d.parrafo(R.SUBTITULO, centrado=True, cursiva=True)

    d.titulo("Escenarios de casos de uso", 2)
    for p in R.INTRO:
        d.parrafo(resolver(p))

    d.titulo("Actores", 3)
    d.parrafo(R.ACTORES_INTRO.format(t=d.n_tabla + 1))
    tabla_actores(d)

    d.titulo("Diagrama de casos de uso", 3)
    d.parrafo(R.DIAGRAMA_INTRO.format(f=d.n_figura + 1))
    escalas = [("casos_de_uso",) + d.figura(pngs["resumen_casos_de_uso"][0], "Diagrama de casos de uso del sistema")]

    d.titulo("Escenarios", 3)
    d.parrafo(resolver(R.ESCENARIOS_INTRO))
    for c in R.CASOS:
        escenario(d, c)

    d.titulo("Diagramas UML actualizados", 2)
    d.parrafo(R.UML_INTRO)
    for n, (archivo, subtitulo, titulo, texto) in enumerate(R.DIAGRAMAS_UML, start=1):
        # Sin subtítulo, la figura continúa la sección anterior (las dos vistas del diagrama de clases).
        if subtitulo:
            d.titulo(subtitulo, 3)
        d.parrafo(texto.format(f=d.n_figura + 1))
        ultima = n == len(R.DIAGRAMAS_UML)
        escalas.append((archivo,) + d.figura(pngs[archivo][0], titulo, restaurar_vertical=not ultima))

    d.guardar(salida)
    return d, escalas


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--plantuml", required=True, type=Path, help="ruta a plantuml.jar")
    parser.add_argument("--salida", type=Path, default=AQUI / "build" / "SAD-UCB_Casos_de_uso_y_UML_resumen.docx")
    parser.add_argument("--build", type=Path, default=AQUI / "build" / "resumen")
    args = parser.parse_args()

    problemas = validar()
    if problemas:
        print("Problemas en los datos:\n  " + "\n  ".join(problemas))
        raise SystemExit(1)

    carpeta_puml, carpeta_png = args.build / "puml", args.build / "png"
    for carpeta in (carpeta_puml, carpeta_png):
        if carpeta.exists():
            shutil.rmtree(carpeta)
        carpeta.mkdir(parents=True)
    shutil.copy(AQUI / "uml" / "estilo.iuml", carpeta_puml / "estilo.iuml")

    fuentes = [carpeta_puml / "resumen_casos_de_uso.puml"]
    fuentes[0].write_text(puml_casos_de_uso(), encoding="utf-8")
    for archivo, _, _, _ in R.DIAGRAMAS_UML:
        destino = carpeta_puml / f"{archivo}.puml"
        destino.write_text(resolver((AQUI / "uml" / f"{archivo}.puml").read_text(encoding="utf-8")), encoding="utf-8")
        fuentes.append(destino)

    pngs = renderizar(args.plantuml, fuentes, carpeta_png)
    documento, escalas = construir(pngs, args.salida)
    print(f"Casos de uso: {len(R.CASOS)} · escenarios: {len(R.CASOS)} · "
          f"tablas: {documento.n_tabla} · figuras: {documento.n_figura}")
    for clave, numero, escala in escalas:
        print(f"  Figura {numero}: {clave:24} escala {escala:.2f}" + ("  ← revisar" if escala < 0.6 else ""))
    print(f"Documento: {args.salida}")


if __name__ == "__main__":
    main()
