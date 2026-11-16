"""Fonte do modelo da ave de fole (PLAN-0010). Gera ave_de_fole.geo.json.

    uv run modelos/ave_de_fole.py ../../src/main/resources/assets/vaporescama/geo/entity/ave_de_fole.geo.json

Ave noturna cujo peito é um fole de couro: enche no aviso e sopra ar quente para baixo pelo bocal da barriga (brasa).
Asas de membrana de couro (o drop). Sem parte quebrável. Frente para -Z; voa.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("ave_de_fole")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 7, 0), "raiz", cubos=[
    ((-3, 5, -4), (6, 5, 8)),                 # fole do peito
    ((-3.5, 7, -3), (7, 1, 6)),               # aro de latão do fole
])
e.osso("bocal", (0, 5, 0), "corpo", cubos=[
    ((-1, 3, -1), (2, 2, 2)),                 # bocal de latão
])
e.osso("brasa", (0, 3, 0), "bocal", cubos=[
    ((-0.5, 2, -0.5), (1, 1, 1)),
])
e.osso("cabeca", (0, 9, -4), "corpo", cubos=[
    ((-2, 8, -8), (4, 4, 4)),
    ((-1, 8.5, -11), (2, 2, 3)),              # bico de cobre
    ((-2.5, 10, -7), (1, 1, 1)),              # olho
    ((1.5, 10, -7), (1, 1, 1)),
])
e.osso("cauda", (0, 8, 4), "corpo", cubos=[
    ((-2, 8, 4), (4, 1, 5)),
])
e.lado("asa", (3, 9, 0), "corpo", None, [((3, 8.5, -3), (7, 1, 6))])
e.lado("asa_ponta", (10, 9, 0), "asa_esq", None, [((10, 8.5, -2), (6, 1, 4))])
e.lado("perna", (1.5, 5, 1), "corpo", None, [((1, 1, 0.5), (1, 4, 1))])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2.5, altura=1)
