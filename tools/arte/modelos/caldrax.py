"""Fonte do modelo do Caldrax. Gera caldrax.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/caldrax.py ../../src/main/resources/assets/vaporescama/geo/entity/caldrax.geo.json

Wyvern de caverna: quatro patas não, duas pernas e asas que servem de braço. Frente para -Z.
Partes quebráveis: chifre e cauda (ossos separados, material "parte"). Tocos ficam escondidos até a quebra.
"""
import json
import sys

OSSOS = []


def osso(nome, pivo, pai=None, rot=None, cubos=()):
    b = {"name": nome, "pivot": list(pivo)}
    if pai:
        b["parent"] = pai
    if rot:
        b["rotation"] = list(rot)
    b["cubes"] = [dict(origin=list(o), size=list(s), uv=[0, 0], **extra) for o, s, *resto in cubos for extra in [resto[0] if resto else {}]]
    OSSOS.append(b)


def lado(nome, pivo, pai, rot, cubos):
    """Osso do lado esquerdo (+X) e o espelho no direito (-X)."""
    osso(nome + "_esq", pivo, pai, rot, cubos)
    px, py, pz = pivo
    esp = [((-(o[0] + s[0]), o[1], o[2]), s, {"mirror": True}) for o, s, *_ in cubos]
    r = None if rot is None else (rot[0], -rot[1], -rot[2])
    osso(nome + "_dir", (-px, py, pz), pai if pai in (None, "corpo", "raiz") else pai.replace("_esq", "_dir"), r, esp)


osso("raiz", (0, 0, 0))
osso("corpo", (0, 22, 0), "raiz", cubos=[
    ((-9, 15, -12), (18, 13, 24)),            # tronco
    ((-10, 18, -13), (20, 11, 9)),            # ombros, mais largos que o quadril
    ((-8, 13, -10), (16, 2, 20)),             # ventre
    ((-6, 28, -9), (12, 2, 18)),              # dorso
])
osso("placas", (0, 30, 0), "corpo", cubos=[   # placas quentes do dorso (brasa)
    ((-1, 30, -8), (2, 3, 4)),
    ((-1, 30, -2), (2, 4, 4)),
    ((-1, 30, 4), (2, 3, 4)),
])
osso("valvulas", (0, 30, 8), "corpo", cubos=[  # proto-máquina: chaminés que assobiam no jato
    ((-6, 28, 6), (3, 7, 3)),
    ((3, 28, 6), (3, 7, 3)),
    ((-6.5, 35, 5.5), (4, 1, 4)),
    ((2.5, 35, 5.5), (4, 1, 4)),
])
osso("pescoco", (0, 24, -11), "corpo", rot=(-20, 0, 0), cubos=[
    ((-4, 20, -21), (8, 9, 11)),
])
osso("cabeca", (0, 25, -20), "pescoco", rot=(20, 0, 0), cubos=[
    ((-6, 22, -30), (12, 9, 11)),             # crânio
    ((-4, 22, -38), (8, 6, 8)),               # focinho
    ((-6.5, 27, -28), (1, 2, 2)),             # olho
    ((5.5, 27, -28), (1, 2, 2)),              # olho
])
osso("mandibula", (0, 22, -26), "cabeca", cubos=[
    ((-4, 19, -37), (8, 3, 11)),
    ((-3, 22, -36), (1, 1, 1)),               # dente
    ((2, 22, -36), (1, 1, 1)),                # dente
])
osso("chifre", (0, 31, -26), "cabeca", rot=(-25, 0, 0), cubos=[
    ((-2, 31, -29), (4, 4, 5)),
    ((-1.5, 35, -28), (3, 4, 3)),
    ((-1, 39, -27), (2, 3, 2)),
])
osso("chifre_toco", (0, 31, -26), "cabeca", rot=(-25, 0, 0), cubos=[
    ((-2, 31, -29), (4, 2, 5)),
])
lado("asa", (9, 26, -6), "corpo", (0, 30, 35), [
    ((9, 25, -7), (14, 3, 3)),                # úmero
])
lado("asa_ante", (23, 26, -6), "asa_esq", (0, 115, -40), [
    ((23, 25, -6.5), (16, 2, 2)),             # antebraço
    ((23, 10, -5.5), (16, 15, 0)),            # membrana
    ((38, 22, -7), (2, 4, 2)),                # garra do punho
])
lado("coxa", (6, 18, 4), "raiz", None, [
    ((4, 9, 0), (6, 11, 8)),
])
lado("canela", (7, 10, 4), "coxa_esq", None, [
    ((5, 2, 3), (4, 8, 4)),
    ((4, 0, -1), (6, 2, 7)),                  # pé
    ((4, 0, -3), (2, 2, 2)),                  # garra
    ((8, 0, -3), (2, 2, 2)),                  # garra
])
osso("cauda", (0, 23, 12), "corpo", cubos=[
    ((-5, 18, 12), (10, 9, 10)),
])
osso("cauda_toco", (0, 23, 22), "cauda", cubos=[
    ((-4, 19, 22), (8, 6, 3)),
])
osso("cauda_meio", (0, 22, 22), "cauda", cubos=[
    ((-4, 19, 22), (8, 7, 10)),
])
osso("cauda_ponta", (0, 21, 32), "cauda_meio", cubos=[
    ((-3, 19, 32), (6, 5, 10)),
    ((-1, 24, 33), (2, 2, 3)),                # espinho quente
    ((-1, 24, 38), (2, 2, 3)),
])

geo = {"format_version": "1.12.0", "minecraft:geometry": [{
    "description": {"identifier": "geometry.caldrax", "texture_width": 64, "texture_height": 64,
                    "visible_bounds_width": 6, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1.5, 0]},
    "bones": OSSOS}]}

if __name__ == "__main__":
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump(geo, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(f"caldrax: {sum(len(b['cubes']) for b in OSSOS)} cubos, {len(OSSOS)} ossos")
