"""Fonte do modelo do lagarto de fuligem (PLAN-0010). Gera lagarto_de_fuligem.geo.json.

    uv run modelos/lagarto_de_fuligem.py ../../src/main/resources/assets/vaporescama/geo/entity/lagarto_de_fuligem.geo.json

Lagarto pequeno e escuro de fuligem, que anda em bando perto de lava. A glândula de óleo do pescoço fica acesa (é
quente: brasa) e é o drop. Sem parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("lagarto_de_fuligem")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 3, 0), "raiz", cubos=[
    ((-2, 1, -5), (4, 3, 10)),
    ((-0.5, 4, -3), (1, 1, 6)),               # crista de fuligem
])
e.osso("cabeca", (0, 3, -5), "corpo", cubos=[
    ((-1.5, 1.5, -9), (3, 2, 4)),
    ((-1.5, 3, -8), (1, 1, 1)),               # olho
    ((0.5, 3, -8), (1, 1, 1)),                # olho
    ((-1, 0.5, -7), (2, 1, 2)),               # glândula de óleo, acesa
])
e.osso("mandibula", (0, 1.5, -6), "cabeca", cubos=[
    ((-1, 1, -9), (2, 1, 3)),
])
e.osso("cauda", (0, 3, 5), "corpo", cubos=[
    ((-1, 1.5, 5), (2, 2, 5)),
])
e.osso("cauda_ponta", (0, 2.5, 10), "cauda", cubos=[
    ((-0.5, 1.5, 10), (1, 1, 5)),
])
e.lado("pata_frente", (2, 2, -3), "corpo", None, [((2, 0, -4), (2, 2, 2))])
e.lado("pata_tras", (2, 2, 3), "corpo", None, [((2, 0, 2), (2, 2, 2))])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1, altura=0.5)
