#!/usr/bin/env python3
"""Genera «Escenarios de casos de uso y diagramas UML actualizados» de SAD-UCB (.docx).

Fuentes: datos/ (casos de uso, actores, trazabilidad, textos) y uml/ (diagramas PlantUML escritos a mano).
Los diagramas de casos de uso se generan desde datos/, así que códigos y nombres no pueden divergir.
Salida: un .docx con el formato del documento de tesis (Times New Roman 12, interlineado 1,5, tamaño carta,
tablas y figuras al estilo APA 7).

Uso:
    python generar.py --plantuml RUTA/plantuml.jar [--salida RUTA/documento.docx]

Requisitos: python-docx y Java 21 (PlantUML 1.2026.x; el motor smetana evita depender de Graphviz).
"""

import argparse
import re
import shutil
import struct
import subprocess
import sys
import textwrap
from pathlib import Path

from docx import Document
from docx.enum.section import WD_ORIENT, WD_SECTION
from docx.enum.style import WD_STYLE_TYPE
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

AQUI = Path(__file__).resolve().parent
REPO = AQUI.parent.parent
sys.path.insert(0, str(AQUI))

from datos import (  # noqa: E402
    ACTORES, CASOS, FLUJOS_COMUNES, FUERA_DEL_CATALOGO, GENERALIZACIONES, MODULOS, POR_ID, REQUISITOS, resolver,
    validar,
)
from datos import textos  # noqa: E402
from datos.diagramas import DIAGRAMAS_UML  # noqa: E402

DPI = 200  # igual que «skinparam dpi» en uml/estilo.iuml
FUENTE = "Times New Roman"
FIGURAS_MAQUETADO = {str(n) for n in range(13, 35)} | {"32b"}

ALIAS_ACTOR = {
    "Visitante": ("visitante", "Visitante"),
    "Usuario autenticado": ("usuario", "Usuario\\nautenticado"),
    "Administrador del sistema": ("administrador", "Administrador del sistema"),
    "Miembro del proyecto": ("miembro", "Miembro del\\nproyecto"),
    "Revisor": ("revisor", "Revisor\\n(Gerente / Supervisor)"),
    "Operativo": ("operativo", "Operativo\\n(Senior / Junior)"),
    "Servicio de IA": ("ia", "Servicio de IA\\n(RAG + Gemini)"),
}

# Servicios de la API que no corresponden a ningún caso de uso, con su motivo.
SOLO_API = {
    "POST /api/v1/proyectos/{id}/miembros":
        "Solo API: agregado directo por identificador, anterior a las invitaciones; sin interfaz.",
    "PUT /api/v1/ciclos/{id}": "Solo API: la interfaz no edita ciclos.",
    "DELETE /api/v1/ciclos/{id}": "Solo API: la interfaz no elimina ciclos.",
}

GRIS = "F2F2F2"
AZUL = "DCE6F2"


# ---------------------------------------------------------------------------------------------------------------
# Diagramas de casos de uso (PlantUML generado desde datos/)
# ---------------------------------------------------------------------------------------------------------------

def _alias_cu(caso):
    return "uc_" + caso["id"].replace("-", "_")


def _etiqueta_cu(caso):
    return caso["codigo"] + "\\n" + "\\n".join(textwrap.wrap(caso["nombre"], 26))


def _cabecera_puml():
    return ["@startuml", "!pragma layout smetana", "!include estilo.iuml", "left to right direction"]


def puml_general():
    lineas = _cabecera_puml()
    for actor in ACTORES:
        alias, etiqueta = ALIAS_ACTOR[actor["nombre"]]
        lineas.append(f'actor "{etiqueta}" as {alias}')
    lineas.append('rectangle "SAD-UCB" {')
    for i, modulo in enumerate(MODULOS):
        codigos = [c["codigo"] for c in CASOS if c["modulo"] == i]
        etiqueta = "\\n".join(textwrap.wrap(modulo, 24))
        lineas.append(f'  usecase "{etiqueta}\\n({codigos[0]} a {codigos[-1]})" as mod{i}')
    lineas.append("}")
    for i in range(len(MODULOS)):
        primarios, secundarios = [], []
        for c in CASOS:
            if c["modulo"] != i or not c["actores"]:
                continue
            if c["actores"][0] not in primarios:
                primarios.append(c["actores"][0])
            for s in c["actores"][1:]:
                if s not in secundarios:
                    secundarios.append(s)
        lineas += [f"{ALIAS_ACTOR[a][0]} --> mod{i}" for a in primarios]
        lineas += [f"mod{i} --> {ALIAS_ACTOR[a][0]}" for a in secundarios]
    lineas += [f"{ALIAS_ACTOR[h][0]} --|> {ALIAS_ACTOR[p][0]}" for h, p in GENERALIZACIONES]
    lineas.append("@enduml")
    return "\n".join(lineas) + "\n"


def puml_modulo(indice):
    casos = [c for c in CASOS if c["modulo"] == indice]
    actores = []
    for c in casos:
        for a in c["actores"]:
            if a not in actores:
                actores.append(a)
    lineas = _cabecera_puml()
    for a in actores:
        alias, etiqueta = ALIAS_ACTOR[a]
        lineas.append(f'actor "{etiqueta}" as {alias}')
    lineas.append(f'rectangle "SAD-UCB · {MODULOS[indice]}" {{')
    for c in casos:
        estereotipo = " <<por implementar>>" if c["estado"] != "Implementado" else ""
        lineas.append(f'  usecase "{_etiqueta_cu(c)}" as {_alias_cu(c)}{estereotipo}')
    lineas.append("}")
    for c in casos:
        if c["actores"]:
            lineas.append(f"{ALIAS_ACTOR[c['actores'][0]][0]} --> {_alias_cu(c)}")
            lineas += [f"{_alias_cu(c)} --> {ALIAS_ACTOR[s][0]}" for s in c["actores"][1:]]
        # norank: las relaciones entre casos de uso no reordenan las columnas del diagrama.
        lineas += [f"{_alias_cu(c)} .[norank].> {_alias_cu(POR_ID[i])} : <<include>>" for i in c.get("incluye", [])]
        lineas += [f"{_alias_cu(c)} .[norank].> {_alias_cu(POR_ID[e])} : <<extend>>" for e in c.get("extiende", [])]
    lineas += [f"{ALIAS_ACTOR[h][0]} --|> {ALIAS_ACTOR[p][0]}" for h, p in GENERALIZACIONES
               if h in actores and p in actores]
    lineas.append("@enduml")
    return "\n".join(lineas) + "\n"


def renderizar(jar, fuentes, destino):
    destino.mkdir(parents=True, exist_ok=True)
    comando = ["java", "-Djava.awt.headless=true", "-jar", str(jar), "-tpng", "-charset", "UTF-8", "-o",
               str(destino)] + [str(f) for f in fuentes]
    r = subprocess.run(comando, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode != 0:
        sys.stderr.write(r.stdout + r.stderr)
        raise SystemExit("PlantUML no pudo renderizar los diagramas")
    pngs = {}
    for f in fuentes:
        paginas = sorted(destino.glob(f"{f.stem}*.png"))
        paginas = [p for p in paginas if re.fullmatch(re.escape(f.stem) + r"(_\d{3})?\.png", p.name)]
        pngs[f.stem] = paginas
    return pngs


# ---------------------------------------------------------------------------------------------------------------
# Cobertura de la API
# ---------------------------------------------------------------------------------------------------------------

def endpoints_implementados():
    raiz = REPO / "src" / "main" / "java" / "bo" / "edu" / "ucb" / "saducb"
    encontrados = []
    for archivo in sorted(raiz.rglob("*Controller.java")):
        s = archivo.read_text(encoding="utf-8")
        base = re.search(r'@RequestMapping\(\s*"([^"]*)"\s*\)', s)
        base = base.group(1) if base else ""
        for m in re.finditer(r"@(Get|Post|Put|Delete|Patch)Mapping(?:\(([^)]*)\))?", s):
            argumentos = (m.group(2) or "").strip()
            literal = re.match(r'(?:(?:value|path)\s*=\s*)?"([^"]*)"', argumentos)
            ruta = literal.group(1) if literal else ""
            completa = ruta if ruta.startswith("/api") else base + ruta
            encontrados.append(f"{m.group(1).upper()} {completa}")
    return encontrados


def reporte_cobertura(endpoints):
    declarados = {e: [c["codigo"] for c in CASOS if e in c.get("endpoints", [])] for e in endpoints}
    sin_cu = [e for e, cus in declarados.items() if not cus and e not in SOLO_API]
    todos_declarados = {e for c in CASOS for e in c.get("endpoints", [])}
    inexistentes = sorted(todos_declarados - set(endpoints))
    figuras_malas = sorted({f"{c['codigo']}: Figura {f}" for c in CASOS for f in c.get("figuras", [])
                            if f not in FIGURAS_MAQUETADO})
    print(f"Servicios de la API: {len(endpoints)} · cubiertos por algún CU: "
          f"{sum(1 for v in declarados.values() if v)} · solo API: {len(SOLO_API)}")
    for e in sin_cu:
        print(f"  ADVERTENCIA sin caso de uso: {e}")
    for e in inexistentes:
        print(f"  ERROR servicio declarado en un CU que no existe en el código: {e}")
    for f in figuras_malas:
        print(f"  ERROR figura inexistente en el maquetado: {f}")
    return not (sin_cu or inexistentes or figuras_malas)


# ---------------------------------------------------------------------------------------------------------------
# Documento Word
# ---------------------------------------------------------------------------------------------------------------

_ORDEN_TBLPR = ["tblStyle", "tblpPr", "tblOverlap", "bidiVisual", "tblStyleRowBandSize", "tblStyleColBandSize", "tblW",
                "jc", "tblCellSpacing", "tblInd", "tblBorders", "shd", "tblLayout", "tblCellMar", "tblLook"]
_ORDEN_TCPR = ["cnfStyle", "tcW", "gridSpan", "hMerge", "vMerge", "tcBorders", "shd", "noWrap", "tcMar",
               "textDirection", "tcFitText", "vAlign", "hideMark"]


def _insertar_ordenado(padre, elemento, orden):
    nombre = elemento.tag.split("}")[1]
    for existente in padre.findall(qn(f"w:{nombre}")):
        padre.remove(existente)
    for sucesor in orden[orden.index(nombre) + 1:]:
        siguiente = padre.find(qn(f"w:{sucesor}"))
        if siguiente is not None:
            siguiente.addprevious(elemento)
            return
    padre.append(elemento)


def _fuente_times(elemento):
    rpr = elemento.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = OxmlElement("w:rFonts")
        rpr.insert(0, rfonts)
    for atributo in ("w:asciiTheme", "w:hAnsiTheme", "w:eastAsiaTheme", "w:cstheme"):
        if rfonts.get(qn(atributo)) is not None:
            del rfonts.attrib[qn(atributo)]
    for atributo in ("w:ascii", "w:hAnsi", "w:eastAsia", "w:cs"):
        rfonts.set(qn(atributo), FUENTE)
    color = rpr.find(qn("w:color"))
    if color is not None:
        rpr.remove(color)
    idioma = rpr.find(qn("w:lang"))
    if idioma is None:
        idioma = OxmlElement("w:lang")
        rpr.append(idioma)
    idioma.set(qn("w:val"), "es-BO")


def _sombrear(celda, color):
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), color)
    _insertar_ordenado(celda._tc.get_or_add_tcPr(), shd, _ORDEN_TCPR)


def _bordes_apa(tabla):
    bordes = OxmlElement("w:tblBorders")
    for borde, grosor, color in (("top", 8, "000000"), ("left", 0, None), ("bottom", 8, "000000"),
                                 ("right", 0, None), ("insideH", 4, "BFBFBF"), ("insideV", 0, None)):
        e = OxmlElement(f"w:{borde}")
        if grosor:
            e.set(qn("w:val"), "single")
            e.set(qn("w:sz"), str(grosor))
            e.set(qn("w:space"), "0")
            e.set(qn("w:color"), color)
        else:
            e.set(qn("w:val"), "nil")
        bordes.append(e)
    _insertar_ordenado(tabla._tbl.tblPr, bordes, _ORDEN_TBLPR)


def _repetir_encabezado(fila):
    marca = OxmlElement("w:tblHeader")
    marca.set(qn("w:val"), "true")
    fila._tr.get_or_add_trPr().append(marca)


def _enumerar(items):
    items = list(items)
    if not items:
        return ""
    return items[0] if len(items) == 1 else ", ".join(items[:-1]) + " y " + items[-1]


def _dimensiones_png(ruta):
    with open(ruta, "rb") as f:
        cabecera = f.read(24)
    return struct.unpack(">II", cabecera[16:24])


class Tabla:
    def __init__(self, documento, anchos, estilo="Tabla texto"):
        self.anchos = anchos
        self.estilo = estilo
        self.t = documento.add_table(rows=0, cols=len(anchos))
        self.t.alignment = WD_TABLE_ALIGNMENT.CENTER
        self.t.autofit = False
        _bordes_apa(self.t)
        for i, ancho in enumerate(anchos):
            self.t.columns[i].width = Cm(ancho)

    def fila(self):
        r = self.t.add_row()
        for i, celda in enumerate(r.cells):
            celda.width = Cm(self.anchos[i])
        return r

    def fila_completa(self, texto, color=AZUL, negrita=True, centrado=True):
        r = self.fila()
        celda = r.cells[0].merge(r.cells[-1])
        self.escribir(celda, texto, negrita=negrita, centrado=centrado)
        if color:
            _sombrear(celda, color)
        return celda

    def escribir(self, celda, texto, negrita=False, cursiva=False, centrado=False, prefijo=None, nuevo=False):
        p = celda.add_paragraph(style=self.estilo) if nuevo else celda.paragraphs[0]
        p.style = self.estilo
        if prefijo:
            p.add_run(prefijo).bold = True
        run = p.add_run(texto)
        run.bold = negrita
        run.italic = cursiva
        if centrado:
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        return p

    def encabezado(self, titulos):
        r = self.fila()
        for celda, titulo in zip(r.cells, titulos):
            self.escribir(celda, titulo, negrita=True)
            _sombrear(celda, GRIS)
        _repetir_encabezado(r)
        return r


class Documento:
    ANCHO_VERTICAL = 16.09
    ANCHO_HORIZONTAL = 22.44

    def __init__(self):
        self.doc = Document()
        self.n_tabla = 0
        self.n_figura = 0
        self._estilos()
        self._pagina(self.doc.sections[0], horizontal=False)
        props = self.doc.core_properties
        props.title = textos.TITULO
        props.author = "Andrés Mauricio Avilés Camacho"
        props.comments = "Generado desde docs/tesis del repositorio sad-ucb-backend."

    def _estilos(self):
        estilos = self.doc.styles
        normal = estilos["Normal"]
        normal.font.name = FUENTE
        normal.font.size = Pt(12)
        _fuente_times(normal.element)
        pf = normal.paragraph_format
        pf.line_spacing = 1.5
        pf.space_before = Pt(0)
        pf.space_after = Pt(0)
        pf.first_line_indent = Cm(1.27)
        pf.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
        for nivel, (alineacion, cursiva) in {1: (WD_ALIGN_PARAGRAPH.CENTER, False),
                                              2: (WD_ALIGN_PARAGRAPH.LEFT, False),
                                              3: (WD_ALIGN_PARAGRAPH.LEFT, False),
                                              4: (WD_ALIGN_PARAGRAPH.LEFT, True)}.items():
            e = estilos[f"Heading {nivel}"]
            e.font.name = FUENTE
            e.font.size = Pt(12)
            e.font.bold = True
            e.font.italic = cursiva
            _fuente_times(e.element)
            e.font.color.rgb = RGBColor(0, 0, 0)
            pf = e.paragraph_format
            pf.alignment = alineacion
            pf.first_line_indent = Cm(0)
            pf.left_indent = Cm(0)
            pf.space_before = Pt(12)
            pf.space_after = Pt(6)
            pf.line_spacing = 1.5
            pf.keep_with_next = True
        for nombre, tamano in (("Tabla texto", 11), ("Tabla pequeña", 9.5)):
            e = estilos.add_style(nombre, WD_STYLE_TYPE.PARAGRAPH)
            e.base_style = normal
            e.font.size = Pt(tamano)
            pf = e.paragraph_format
            pf.line_spacing = 1.0
            pf.first_line_indent = Cm(0)
            pf.alignment = WD_ALIGN_PARAGRAPH.LEFT
            pf.space_before = Pt(1)
            pf.space_after = Pt(1)
        e = estilos.add_style("Leyenda APA", WD_STYLE_TYPE.PARAGRAPH)
        e.base_style = normal
        pf = e.paragraph_format
        pf.first_line_indent = Cm(0)
        pf.alignment = WD_ALIGN_PARAGRAPH.LEFT
        pf.keep_with_next = True

    @staticmethod
    def _pagina(seccion, horizontal):
        if horizontal:
            seccion.orientation = WD_ORIENT.LANDSCAPE
            seccion.page_width, seccion.page_height = Cm(27.94), Cm(21.59)
        else:
            seccion.orientation = WD_ORIENT.PORTRAIT
            seccion.page_width, seccion.page_height = Cm(21.59), Cm(27.94)
        seccion.top_margin = seccion.bottom_margin = seccion.left_margin = Cm(2.5)
        seccion.right_margin = Cm(3.0)

    # --- bloques de texto ---
    def titulo(self, texto, nivel):
        return self.doc.add_heading(texto, level=nivel)

    def parrafo(self, texto, sangria=True, centrado=False, cursiva=False):
        p = self.doc.add_paragraph(style="Normal")
        p.add_run(texto).italic = cursiva
        if not sangria or centrado:
            p.paragraph_format.first_line_indent = Cm(0)
        if centrado:
            p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        return p

    def vineta(self, texto):
        p = self.doc.add_paragraph(style="Normal")
        p.paragraph_format.left_indent = Cm(1.27)
        p.paragraph_format.first_line_indent = Cm(-0.63)
        p.add_run("•\t" + texto)
        p.paragraph_format.tab_stops.add_tab_stop(Cm(1.27))
        return p

    def leyenda(self, tipo, numero, titulo):
        p = self.doc.add_paragraph(style="Leyenda APA")
        p.paragraph_format.space_before = Pt(6)
        p.add_run(f"{tipo} {numero}").bold = True
        self.doc.add_paragraph(style="Leyenda APA").add_run(titulo).italic = True

    def nota(self):
        p = self.doc.add_paragraph(style="Leyenda APA")
        p.paragraph_format.keep_with_next = False
        p.paragraph_format.space_after = Pt(12)
        p.add_run("Nota.").italic = True
        p.add_run(" Elaboración propia.")

    def nueva_tabla(self, titulo, anchos, estilo="Tabla texto"):
        self.n_tabla += 1
        self.leyenda("Tabla", self.n_tabla, titulo)
        return Tabla(self.doc, anchos, estilo)

    def figura(self, png, titulo, restaurar_vertical=True):
        """Inserta la figura; si es apaisada va en su propia sección horizontal. Con restaurar_vertical=False no se
        abre una sección vertical después (útil cuando es lo último del documento, para no dejar una página vacía)."""
        ancho_px, alto_px = _dimensiones_png(png)
        ancho_cm, alto_cm = ancho_px / DPI * 2.54, alto_px / DPI * 2.54
        horizontal = ancho_cm > self.ANCHO_VERTICAL * 1.15 and ancho_cm > alto_cm * 1.15
        if horizontal:
            self._pagina(self.doc.add_section(WD_SECTION.NEW_PAGE), horizontal=True)
            maximo_ancho, maximo_alto = self.ANCHO_HORIZONTAL, 13.9
        else:
            maximo_ancho, maximo_alto = self.ANCHO_VERTICAL, 20.0
        escala = min(1.0, maximo_ancho / ancho_cm, maximo_alto / alto_cm)
        self.n_figura += 1
        self.leyenda("Figura", self.n_figura, titulo)
        p = self.doc.add_paragraph(style="Leyenda APA")
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.line_spacing = 1.0
        p.add_run().add_picture(str(png), width=Cm(ancho_cm * escala))
        self.nota()
        if horizontal and restaurar_vertical:
            self._pagina(self.doc.add_section(WD_SECTION.NEW_PAGE), horizontal=False)
        return self.n_figura, escala

    # --- tablas específicas ---
    def tabla_actores(self):
        t = self.nueva_tabla("Actores del sistema", [3.8, 3.4, 5.6, 3.2])
        t.encabezado(["Actor", "Tipo", "Descripción", "Equivalencia en el diseño inicial"])
        for a in ACTORES:
            r = t.fila()
            t.escribir(r.cells[0], a["nombre"], negrita=True)
            t.escribir(r.cells[1], a["tipo"])
            t.escribir(r.cells[2], a["descripcion"])
            t.escribir(r.cells[3], a["equivalencia"])
        self.nota()

    def tabla_flujos(self):
        t = self.nueva_tabla("Flujos alternos comunes", [1.8, 3.4, 10.8])
        t.encabezado(["Código", "Situación", "Respuesta del sistema"])
        for codigo, situacion, respuesta in FLUJOS_COMUNES:
            r = t.fila()
            t.escribir(r.cells[0], codigo, negrita=True)
            t.escribir(r.cells[1], situacion)
            t.escribir(r.cells[2], respuesta)
        self.nota()

    def tabla_catalogo(self):
        t = self.nueva_tabla("Catálogo de casos de uso", [1.4, 5.0, 3.3, 2.6, 1.3, 2.4], estilo="Tabla pequeña")
        t.encabezado(["CU", "Caso de uso", "Actor(es)", "RF / RNF / HU", "Fig.", "Estado"])
        for i, modulo in enumerate(MODULOS):
            t.fila_completa(f"{i + 1}. {modulo}", color=AZUL, centrado=False)
            for c in CASOS:
                if c["modulo"] != i:
                    continue
                r = t.fila()
                t.escribir(r.cells[0], c["codigo"], negrita=True)
                t.escribir(r.cells[1], c["nombre"])
                t.escribir(r.cells[2], ", ".join(c["actores"]) or "(sistema)")
                t.escribir(r.cells[3], ", ".join(c.get("rf", []) + c.get("rnf", []) + c.get("hu", [])) or "—")
                t.escribir(r.cells[4], ", ".join(c.get("figuras", [])) or "—")
                t.escribir(r.cells[5], "Implementado" if c["estado"] == "Implementado" else "Por implementar")
        self.nota()

    def _referencias(self, c):
        partes = []
        for clave in ("rf", "rnf", "hu"):
            if c.get(clave):
                partes.append(", ".join(c[clave]))
        figuras = c.get("figuras", [])
        if figuras:
            partes.append(("Figura " if len(figuras) == 1 else "Figuras ") + _enumerar(figuras))
        else:
            partes.append("Sin figura en el maquetado")
        partes += [f"«include» {POR_ID[i]['codigo']}" for i in c.get("incluye", [])]
        partes += [f"«extend» {POR_ID[e]['codigo']}" for e in c.get("extiende", [])]
        incluido_por = [x["codigo"] for x in CASOS if c["id"] in x.get("incluye", [])]
        extendido_por = [x["codigo"] for x in CASOS if c["id"] in x.get("extiende", [])]
        if incluido_por:
            partes.append("incluido por " + _enumerar(incluido_por))
        if extendido_por:
            partes.append("extendido por " + _enumerar(extendido_por))
        return " · ".join(partes)

    def _actores(self, c):
        if not c["actores"]:
            incluido_por = [x["codigo"] for x in CASOS if c["id"] in x.get("incluye", [])]
            return "Sin actor directo: lo ejecuta el sistema dentro de " + _enumerar(incluido_por)
        primario, secundarios = c["actores"][0], c["actores"][1:]
        if not secundarios:
            return primario
        return f"{primario} (primario); " + ", ".join(f"{s} (secundario)" for s in secundarios)

    def escenario(self, c):
        t = self.nueva_tabla(f"Escenario del caso de uso {c['codigo']}: {c['nombre']}", [3.4, 4.6, 8.0])

        def campo(etiqueta, lineas, negrita=False):
            r = t.fila()
            t.escribir(r.cells[0], etiqueta, negrita=True)
            _sombrear(r.cells[0], GRIS)
            valor = r.cells[1].merge(r.cells[2])
            for n, linea in enumerate(lineas):
                t.escribir(valor, linea, negrita=negrita, nuevo=n > 0)

        campo("Caso de uso", [f"{c['codigo']} {c['nombre']}"], negrita=True)
        campo("Actor(es)", [self._actores(c)])
        campo("Tipo", [c["tipo"]])
        campo("Propósito", [resolver(c["proposito"])])
        campo("Resumen", [resolver(c["resumen"])])
        campo("Referencias cruzadas", [self._referencias(c)])
        estado = c["estado"] if c["estado"] == "Implementado" else "Por implementar (sprint final de integración de IA)"
        campo("Estado", [estado], negrita=c["estado"] != "Implementado")
        campo("Precondiciones", [f"• {resolver(p)}" for p in c["precondiciones"]])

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
        alternos = sorted(c.get("alternos", []),
                          key=lambda a: (int(re.match(r"\d+", a[0]).group(0)), a[0]))
        if not alternos:
            t.fila_completa("No aplica.", color=None, negrita=False, centrado=False)
        for referencia, texto in alternos:
            r = t.fila()
            t.escribir(r.cells[0].merge(r.cells[2]), resolver(texto), prefijo=f"{referencia}. ")

        t.fila_completa("Postcondiciones")
        r = t.fila()
        celda = r.cells[0].merge(r.cells[2])
        for n, post in enumerate(c["postcondiciones"]):
            t.escribir(celda, f"• {resolver(post)}", nuevo=n > 0)

        if c.get("nota"):
            t.fila_completa("Observaciones")
            r = t.fila()
            t.escribir(r.cells[0].merge(r.cells[2]), resolver(c["nota"]))
        self.nota()

    def tabla_trazabilidad(self):
        t = self.nueva_tabla("Trazabilidad de requerimientos e historias de usuario hacia los casos de uso",
                             [1.5, 3.4, 3.0, 2.5, 5.6], estilo="Tabla pequeña")
        t.encabezado(["Req.", "Descripción", "Casos de uso", "Situación", "Observación"])
        for codigo, descripcion, ids, situacion, observacion in REQUISITOS:
            r = t.fila()
            t.escribir(r.cells[0], codigo, negrita=True)
            t.escribir(r.cells[1], descripcion)
            t.escribir(r.cells[2], ", ".join(POR_ID[i]["codigo"] for i in ids) or "—")
            t.escribir(r.cells[3], situacion)
            t.escribir(r.cells[4], observacion or "—")
        self.nota()

    def tabla_fuera_del_catalogo(self):
        t = self.nueva_tabla("Funcionalidades fuera del catálogo de casos de uso", [5.5, 10.5])
        t.encabezado(["Funcionalidad", "Motivo"])
        for funcionalidad, motivo in FUERA_DEL_CATALOGO:
            r = t.fila()
            t.escribir(r.cells[0], funcionalidad)
            t.escribir(r.cells[1], motivo)
        self.nota()

    def tabla_api(self, endpoints):
        t = self.nueva_tabla("Correspondencia entre los servicios de la API y los casos de uso", [8.2, 2.8, 5.0],
                             estilo="Tabla pequeña")
        t.encabezado(["Servicio (método y ruta)", "Casos de uso", "Observación"])
        filas = []
        for e in endpoints:
            cus = [c["codigo"] for c in CASOS if e in c.get("endpoints", [])]
            filas.append((e, ", ".join(cus) or "—", SOLO_API.get(e, "")))
        for c in CASOS:
            for e in c.get("endpoints_planeados", []):
                filas.append((e, c["codigo"], "Por implementar."))
        for e, cus, observacion in sorted(filas, key=lambda f: (f[0].split(" ", 1)[1], f[0])):
            r = t.fila()
            t.escribir(r.cells[0], e)
            t.escribir(r.cells[1], cus)
            t.escribir(r.cells[2], observacion or "—")
        self.nota()

    def guardar(self, ruta):
        ruta.parent.mkdir(parents=True, exist_ok=True)
        self.doc.save(str(ruta))


def construir(pngs, endpoints, salida):
    d = Documento()
    d.titulo(textos.TITULO, 1)
    d.parrafo(textos.SUBTITULO, centrado=True, cursiva=True)

    d.titulo("Escenarios de casos de uso", 2)
    for p in textos.INTRO:
        d.parrafo(p)
    d.titulo("Convenciones", 3)
    for p in textos.CONVENCIONES:
        d.parrafo(p)

    d.titulo("Actores del sistema", 3)
    d.parrafo(textos.ACTORES_INTRO.format(t=d.n_tabla + 1))
    d.tabla_actores()

    d.titulo("Flujos alternos comunes", 3)
    d.parrafo(textos.FLUJOS_INTRO.format(t=d.n_tabla + 1))
    d.tabla_flujos()

    d.titulo("Catálogo de casos de uso", 3)
    implementados = sum(1 for c in CASOS if c["estado"] == "Implementado")
    d.parrafo(textos.CATALOGO_INTRO.format(t=d.n_tabla + 1, n=len(CASOS), m=len(MODULOS), impl=implementados,
                                           pend=len(CASOS) - implementados))
    d.tabla_catalogo()

    d.titulo("Diagramas de casos de uso", 3)
    d.parrafo(textos.DIAGRAMAS_CU_INTRO.format(f=d.n_figura + 1))
    escalas = []
    escalas.append(("uc_00_general",) + d.figura(pngs["uc_00_general"][0], "Diagrama de casos de uso: vista general"))
    for i, modulo in enumerate(MODULOS):
        clave = f"uc_{i + 1:02d}"
        escalas.append((clave,) + d.figura(pngs[clave][0], f"Diagrama de casos de uso: {modulo}"))

    d.titulo("Especificación de los escenarios", 3)
    d.parrafo(textos.ESCENARIOS_INTRO)
    for i, modulo in enumerate(MODULOS):
        d.titulo(f"Módulo {i + 1}. {modulo}", 4)
        for c in CASOS:
            if c["modulo"] == i:
                d.escenario(c)

    d.titulo("Diagramas UML actualizados", 2)
    d.parrafo(textos.UML_INTRO)
    for grupo in DIAGRAMAS_UML:
        d.titulo(grupo["seccion"], 3)
        d.parrafo(resolver(grupo["intro"]))
        for archivo, titulo in grupo["figuras"]:
            paginas = pngs[archivo]
            for n, png in enumerate(paginas, start=1):
                sufijo = f" ({n}/{len(paginas)})" if len(paginas) > 1 else ""
                escalas.append((archivo,) + d.figura(png, titulo + sufijo))
        d.parrafo("Cambios respecto de la versión de la etapa de diseño:", sangria=False)
        for cambio in grupo["cambios"]:
            d.vineta(resolver(cambio))

    d.titulo("Anexos", 2)
    d.titulo("Trazabilidad de requerimientos hacia los casos de uso", 3)
    d.parrafo(textos.ANEXO_TRAZ_INTRO.format(t=d.n_tabla + 1, t2=d.n_tabla + 2))
    d.tabla_trazabilidad()
    d.tabla_fuera_del_catalogo()
    d.titulo("Correspondencia entre casos de uso y servicios de la API", 3)
    d.parrafo(textos.ANEXO_API_INTRO.format(t=d.n_tabla + 1))
    d.tabla_api(endpoints)

    d.guardar(salida)
    return d, escalas


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--plantuml", required=True, type=Path, help="ruta a plantuml.jar")
    parser.add_argument("--salida", type=Path, default=AQUI / "build" / "SAD-UCB_Escenarios_y_UML.docx")
    parser.add_argument("--build", type=Path, default=AQUI / "build", help="carpeta de trabajo (puml y png)")
    args = parser.parse_args()

    problemas = validar()
    if problemas:
        print("Problemas en los datos:\n  " + "\n  ".join(problemas))
        raise SystemExit(1)

    carpeta_puml = args.build / "puml"
    carpeta_png = args.build / "png"
    for carpeta in (carpeta_puml, carpeta_png):
        if carpeta.exists():
            shutil.rmtree(carpeta)
        carpeta.mkdir(parents=True)
    shutil.copy(AQUI / "uml" / "estilo.iuml", carpeta_puml / "estilo.iuml")

    fuentes = []

    def escribir_puml(nombre, contenido):
        ruta = carpeta_puml / f"{nombre}.puml"
        ruta.write_text(contenido, encoding="utf-8")
        fuentes.append(ruta)

    escribir_puml("uc_00_general", puml_general())
    for i in range(len(MODULOS)):
        escribir_puml(f"uc_{i + 1:02d}", puml_modulo(i))
    for grupo in DIAGRAMAS_UML:
        for archivo, _ in grupo["figuras"]:
            escribir_puml(archivo, resolver((AQUI / "uml" / f"{archivo}.puml").read_text(encoding="utf-8")))

    pngs = renderizar(args.plantuml, fuentes, carpeta_png)
    endpoints = endpoints_implementados()
    cobertura_ok = reporte_cobertura(endpoints)
    documento, escalas = construir(pngs, endpoints, args.salida)

    print(f"Casos de uso: {len(CASOS)} · tablas: {documento.n_tabla} · figuras: {documento.n_figura}")
    for clave, numero, escala in escalas:
        aviso = "  ← revisar legibilidad" if escala < 0.6 else ""
        print(f"  Figura {numero:>2}: {clave:32} escala {escala:.2f}{aviso}")
    print(f"Documento: {args.salida}")
    if not cobertura_ok:
        raise SystemExit(2)


if __name__ == "__main__":
    main()
