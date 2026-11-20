"""Fonte do modelo da arraia de cobre (PLAN-0037). Gera arraia_de_cobre.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/arraia_de_cobre.py ../../src/main/resources/assets/vaporescama/geo/entity/arraia_de_cobre.geo.json

Montaria construída: arraia chata de chapa de cobre. Corpo em losango (o meio e as duas asas, que ondulam), duas alças de
latão em cima para o piloto, as bexigas de ar de couro por baixo das asas, olhos acesos na frente e a cauda comprida com
a hélice na ponta. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("arraia_de_cobre")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 2, 0), "raiz", cubos=[
    ((-5, 1, -8), (10, 3, 13)),               # meio
    ((-3, 1.5, -10), (6, 2, 2)),              # focinho
    ((-3.5, 4, -6), (1, 1.5, 1)),             # alças de latão
    ((2.5, 4, -6), (1, 1.5, 1)),
    ((-2.75, 2.75, -10.25), (1, 1, 0.25)),    # olhos acesos
    ((1.75, 2.75, -10.25), (1, 1, 0.25)),
])
e.lado("asa", (5, 2.5, -1), "corpo", None, [
    ((5, 1.5, -6), (5, 1.5, 10)),             # asa de chapa
    ((10, 1.75, -4), (4, 1, 6)),              # ponta da asa
])
e.lado("bexiga", (6, 1, -1), "asa_esq", None, [
    ((5.5, 0, -3), (3, 1.5, 4)),              # bexiga de ar por baixo da asa
])
e.osso("cauda", (0, 2.5, 5), "corpo", cubos=[
    ((-0.75, 2, 5), (1.5, 1, 10)),
])
e.osso("helice", (0, 2.5, 15.5), "cauda", cubos=[
    ((-1, 1.5, 15), (2, 2, 1)),               # cubo da hélice
    ((-3.5, 2, 16), (7, 1, 1)),               # pás
    ((-0.5, -1, 16), (1, 7, 1)),
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2.5, altura=1)
