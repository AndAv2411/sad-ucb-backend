"""Fuente única de los casos de uso: agrega los módulos y asigna los códigos CU-01..CU-NN en orden."""

import re

from . import m1_acceso, m2_admin, m3_proyectos, m4_revision, m5_fases_1_3, m6_fase4, m7_fase5_transversales
from .actores import ACTORES, FLUJOS_COMUNES, GENERALIZACIONES, MODULOS
from .trazabilidad import FUERA_DEL_CATALOGO, REQUISITOS

_POR_MODULO = [
    m1_acceso.CASOS,
    m2_admin.CASOS,
    m3_proyectos.CASOS,
    m4_revision.CASOS,
    m5_fases_1_3.CASOS,
    m6_fase4.CASOS,
    m7_fase5_transversales.CASOS,
]

CASOS = []
for _indice, _lista in enumerate(_POR_MODULO):
    for _caso in _lista:
        _c = dict(_caso)
        _c["modulo"] = _indice
        CASOS.append(_c)
for _n, _c in enumerate(CASOS, start=1):
    _c["codigo"] = f"CU-{_n:02d}"

POR_ID = {c["id"]: c for c in CASOS}
if len(POR_ID) != len(CASOS):
    raise ValueError("Hay identificadores de CU repetidos")

_REF = re.compile(r"\{cu:([a-z0-9-]+)\}")


def codigo(id_caso):
    if id_caso not in POR_ID:
        raise KeyError(f"CU desconocido: {id_caso}")
    return POR_ID[id_caso]["codigo"]


def resolver(texto):
    """Reemplaza las referencias {cu:id} por el código CU correspondiente."""
    return _REF.sub(lambda m: codigo(m.group(1)), texto)


def validar():
    """Verifica referencias cruzadas, actores y campos obligatorios; devuelve la lista de problemas."""
    problemas = []
    nombres_actores = {a["nombre"] for a in ACTORES}
    for c in CASOS:
        for campo in ("nombre", "proposito", "resumen", "estado", "precondiciones", "normal", "postcondiciones"):
            if not c.get(campo):
                problemas.append(f"{c['codigo']} sin {campo}")
        for actor in c["actores"]:
            if actor not in nombres_actores:
                problemas.append(f"{c['codigo']} actor desconocido: {actor}")
        for rel in c.get("incluye", []) + c.get("extiende", []):
            if rel not in POR_ID:
                problemas.append(f"{c['codigo']} relación a CU desconocido: {rel}")
        textos = [c["proposito"], c["resumen"], c.get("nota", "")]
        textos += c["precondiciones"] + c["postcondiciones"]
        textos += [t for _, t in c["normal"]] + [t for _, t in c.get("alternos", [])]
        for t in textos:
            for ref in _REF.findall(t):
                if ref not in POR_ID:
                    problemas.append(f"{c['codigo']} referencia desconocida: {ref}")
        pasos = len(c["normal"])
        for ref, _ in c.get("alternos", []):
            numero = int(re.match(r"\d+", ref).group(0))
            if numero > pasos:
                problemas.append(f"{c['codigo']} alterno {ref} apunta a un paso inexistente (hay {pasos})")
    for cod, _, ids, _, _ in REQUISITOS:
        for i in ids:
            if i not in POR_ID:
                problemas.append(f"{cod} referencia CU desconocido: {i}")
    return problemas
