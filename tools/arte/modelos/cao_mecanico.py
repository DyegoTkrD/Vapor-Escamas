"""Fonte do modelo do cão de caça mecânico (PLAN-0010). Gera cao_mecanico.geo.json.

    uv run modelos/cao_mecanico.py ../../src/main/resources/assets/vaporescama/geo/entity/cao_mecanico.geo.json

Cão de ferro que anda com o soldado: caldeirinha de cobre no dorso com a fornalha acesa, mandíbula de mola (o drop),
cauda de mola de latão. Sem parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("cao_mecanico")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 9, 0), "raiz", cubos=[
    ((-3, 7, -6), (6, 6, 12)),
    ((-2, 13, -3), (4, 3, 5)),                # caldeirinha
])
e.osso("fornalha", (0, 14, -3), "corpo", cubos=[
    ((-1, 13.5, -4), (2, 2, 1)),              # brasa da caldeirinha
])
e.osso("cauda", (0, 12, 6), "corpo", rot=(-30, 0, 0), cubos=[
    ((-0.5, 11.5, 6), (1, 1, 5)),             # mola de latão
])
e.osso("cabeca", (0, 11, -6), "corpo", cubos=[
    ((-2.5, 8, -11), (5, 5, 5)),
    ((-2, 11, -11.5), (1, 1, 1)),             # olho
    ((1, 11, -11.5), (1, 1, 1)),              # olho
    ((-2.5, 13, -8), (1, 2, 1)),              # orelha
    ((1.5, 13, -8), (1, 2, 1)),
])
e.osso("mandibula", (0, 8, -10), "cabeca", cubos=[
    ((-1.5, 8, -14), (3, 2, 4)),
])
e.lado("pata_frente", (2, 8, -4), "corpo", None, [((1, 0, -5), (2, 8, 2))])
e.lado("pata_tras", (2, 8, 4), "corpo", None, [((1, 0, 3), (2, 8, 2))])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=1.2)
