#!/usr/bin/env python3
"""Figura 2 de la tesis («Propuesta de solución»): cuatro recuadros con la esquina azul en L de la figura original.

Uso (requiere Pillow; usa la fuente Calibri de Windows):
    python figura_propuesta.py [--salida RUTA.png]
"""

import argparse
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

AQUI = Path(__file__).resolve().parent
FUENTES = Path("C:/Windows/Fonts")
DPI = 300
AZUL = (68, 114, 196)  # #4472C4, el azul de la figura original
NEGRO = (0, 0, 0)

# (título, [(rótulo en negrita o None, texto)])
RECUADROS = [
    ("Soporte lógico", [
        ("Módulo de gestión de usuarios", "cuentas con rol de sistema y roles de auditoría asignados por proyecto."),
        ("Módulo de auditoría", "creación de encargos, equipo por invitación, papeles de trabajo de las 11 sub-fases y "
                                "flujo de revisión."),
        ("Módulo de inteligencia artificial", "sugerencias de riesgos y de candidatos a partidas específicas, "
                                              "fundamentadas en una base de conocimientos."),
        ("Módulo del MPA", "generación del borrador del Memorándum de Planificación de Auditoría y custodia de su "
                           "versión final."),
    ]),
    ("Soporte físico", [
        (None, "El sistema funciona sobre infraestructura en la nube accesible mediante internet, desde equipos "
               "personales o de la institución (computadoras o laptops), sin requerimientos de hardware especializado "
               "más allá de la conexión a internet."),
        (None, "El alojamiento se realiza en Google Cloud, con escalado según la demanda y acceso remoto."),
    ]),
    ("Esquema tecnológico", [
        ("Frontend", "aplicación web en Vue 3."),
        ("Backend", "API REST en Spring Boot, con la lógica de negocio y los cálculos."),
        ("Base de datos", "PostgreSQL con la extensión pgvector."),
        ("Motor de inteligencia artificial", "servicio RAG en Python que consulta la API de Gemini."),
    ]),
    ("Seguridad de la información", [
        (None, "Autenticación con JWT y control de acceso por roles en cada proyecto."),
        (None, "Contraseñas almacenadas con hash y comunicación cifrada (HTTPS)."),
        (None, "Enmascaramiento de los datos sensibles antes de consultar a la IA."),
        (None, "Bitácora inmutable de las acciones críticas."),
    ]),
]


def cm(valor):
    return round(valor / 2.54 * DPI)


def pt(valor):
    return round(valor / 72 * DPI)


ANCHO = cm(16.0)
SEPARACION_X, SEPARACION_Y = cm(0.25), cm(0.6)
BARRA = cm(0.5)
MARGEN = cm(0.28)
SANGRIA = cm(0.42)
TITULO = ImageFont.truetype(str(FUENTES / "calibri.ttf"), pt(13))
NORMAL = ImageFont.truetype(str(FUENTES / "calibri.ttf"), pt(9.5))
NEGRITA = ImageFont.truetype(str(FUENTES / "calibrib.ttf"), pt(9.5))
INTERLINEA = round(pt(9.5) * 1.22)
ENTRE_VINETAS = pt(4)


def envolver(segmentos, ancho):
    """Reparte las palabras en líneas de a lo sumo `ancho` px, respetando la fuente de cada una."""
    palabras = [(p, fuente) for texto, fuente in segmentos for p in texto.split(" ") if p]
    lineas, actual, x = [], [], 0
    for palabra, fuente in palabras:
        w = fuente.getlength(palabra)
        espacio = fuente.getlength(" ") if actual else 0
        if actual and x + espacio + w > ancho:
            lineas.append(actual)
            actual, x, espacio = [], 0, 0
        actual.append((x + espacio, palabra, fuente))
        x += espacio + w
    if actual:
        lineas.append(actual)
    return lineas


def maquetar(vinetas, ancho_texto):
    bloques = []
    for rotulo, texto in vinetas:
        segmentos = ([(rotulo + ":", NEGRITA)] if rotulo else []) + [(texto, NORMAL)]
        bloques.append(envolver(segmentos, ancho_texto - SANGRIA))
    alto = sum(len(b) * INTERLINEA for b in bloques) + ENTRE_VINETAS * (len(bloques) - 1)
    return bloques, alto


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--salida", type=Path, default=AQUI / "build" / "figuras" / "figura_2_propuesta_de_solucion.png")
    args = parser.parse_args()

    ancho_columna = (ANCHO - SEPARACION_X) // 2
    ancho_texto = ancho_columna - BARRA - 2 * MARGEN
    alto_titulo = TITULO.getbbox("Ág")[3]
    maquetas = [maquetar(vinetas, ancho_texto) for _, vinetas in RECUADROS]
    altos = [BARRA + MARGEN + alto_titulo + pt(8) + alto + MARGEN for _, alto in maquetas]
    filas = [max(altos[0], altos[1]), max(altos[2], altos[3])]
    alto_total = filas[0] + SEPARACION_Y + filas[1]

    imagen = Image.new("RGB", (ANCHO, alto_total), "white")
    dibujo = ImageDraw.Draw(imagen)
    for i, ((titulo, _), (bloques, _)) in enumerate(zip(RECUADROS, maquetas)):
        fila, columna = divmod(i, 2)
        x0 = columna * (ancho_columna + SEPARACION_X)
        y0 = 0 if fila == 0 else filas[0] + SEPARACION_Y
        # Esquina en L: barra superior de todo el ancho y barra izquierda de tres cuartos del alto de la fila.
        dibujo.rectangle([x0, y0, x0 + ancho_columna - 1, y0 + BARRA - 1], fill=AZUL)
        dibujo.rectangle([x0, y0, x0 + BARRA - 1, y0 + round(filas[fila] * 0.75)], fill=AZUL)

        xt = x0 + BARRA + MARGEN
        y = y0 + BARRA + MARGEN
        dibujo.text((xt, y), titulo, font=TITULO, fill=NEGRO)
        y += alto_titulo + pt(8)
        for bloque in bloques:
            base = y + NORMAL.getmetrics()[0]
            dibujo.text((xt, base), "•", font=NORMAL, fill=NEGRO, anchor="ls")
            for linea in bloque:
                for dx, palabra, fuente in linea:
                    dibujo.text((xt + SANGRIA + dx, base), palabra, font=fuente, fill=NEGRO, anchor="ls")
                base += INTERLINEA
            y += len(bloque) * INTERLINEA + ENTRE_VINETAS

    args.salida.parent.mkdir(parents=True, exist_ok=True)
    imagen.save(args.salida, dpi=(DPI, DPI))
    print(f"{args.salida} · {ANCHO} x {alto_total} px · {ANCHO / DPI * 2.54:.1f} x {alto_total / DPI * 2.54:.1f} cm")


if __name__ == "__main__":
    main()
