"""Fonte do modelo do besouro couraçado de caverna (PLAN-0010). Gera besouro_couracado.geo.json.

    uv run modelos/besouro_couracado.py ../../src/main/resources/assets/vaporescama/geo/entity/besouro_couracado.geo.json

Besouro baixo e largo, de caverna. A carapaça (parte quebrável, dureza 1: arma fraca ricocheteia) cobre o dorso, com
dois respiros de cobre (o proto-máquina); quebrada, sobra o toco e o dorso mole. Mandíbulas na frente. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("besouro_couracado")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 5, 0), "raiz", cubos=[
    ((-6, 2, -6), (12, 6, 14)),               # tórax e abdome
])
e.osso("carapaca", (0, 8, 1), "corpo", cubos=[
    ((-7, 7, -5), (14, 4, 14)),               # casco
    ((-1, 11, -3), (2, 1, 10)),               # quilha
    ((-4, 11, 4), (2, 2, 2)),                 # respiro de cobre
    ((2, 11, 4), (2, 2, 2)),
])
e.osso("carapaca_toco", (0, 8, 1), "corpo", cubos=[
    ((-6, 7, -3), (12, 1, 10)),
])
e.osso("cabeca", (0, 5, -6), "corpo", cubos=[
    ((-4, 2, -11), (8, 5, 5)),
    ((-4, 5, -12), (1, 1, 1)),                # olho
    ((3, 5, -12), (1, 1, 1)),                 # olho
])
e.lado("mandibula", (3, 3, -11), "cabeca", None, [
    ((2, 2, -15), (2, 2, 4)),
])
e.lado("perna1", (6, 4, -4), "corpo", (0, 25, -20), [((6, 3.5, -4.5), (6, 1, 1))])
e.lado("perna2", (6, 4, 0), "corpo", (0, 0, -20), [((6, 3.5, -0.5), (6, 1, 1))])
e.lado("perna3", (6, 4, 4), "corpo", (0, -25, -20), [((6, 3.5, 3.5), (6, 1, 1))])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=1)
