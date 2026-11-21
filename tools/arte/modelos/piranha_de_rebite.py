"""Fonte do modelo da piranha de rebite (PLAN-0029). Gera piranha_de_rebite.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/piranha_de_rebite.py ../../src/main/resources/assets/vaporescama/geo/entity/piranha_de_rebite.geo.json

Peixe pequeno de chapa de ferro rebitada, em cardume: corpo alto e chato, mandíbula de serra de latão projetada para a
frente, olhos acesos, barbatanas de latão. Sem parte quebrável. Nada sempre. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("piranha_de_rebite")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 3, 0), "raiz", cubos=[
    ((-1.5, 1, -3), (3, 5, 6)),               # corpo alto e chato
    ((-1.75, 3.25, -2), (3.5, 0.5, 4)),       # fiada de rebites ao longo do flanco
    ((-0.25, 6, -1.5), (0.5, 2, 3)),          # barbatana dorsal
    ((-1, 0.5, -1), (2, 0.5, 2)),             # quilha do ventre
])
e.osso("cabeca", (0, 3.5, -3), "corpo", cubos=[
    ((-1.5, 2.5, -5.5), (3, 3, 2.5)),
    ((-1.75, 4, -5), (0.5, 1, 1)),            # olhos
    ((1.25, 4, -5), (0.5, 1, 1)),
])
e.osso("mandibula", (0, 2.5, -3.5), "cabeca", cubos=[
    ((-1.5, 1, -6.5), (3, 1.5, 3.5)),         # mandíbula de serra, projetada
    ((-1.25, 2.5, -6.5), (2.5, 0.5, 0.5)),    # dentes
])
e.osso("cauda", (0, 3.5, 3), "corpo", cubos=[
    ((-0.5, 2.5, 3), (1, 2, 1.5)),
    ((-0.25, 1, 4.5), (0.5, 5, 2)),           # leque da cauda
])
e.lado("nadadeira", (1.5, 2.5, -1), "corpo", (0, 0, -20), [
    ((1.5, 2.25, -1.5), (2, 0.5, 2)),
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1, altura=1)
