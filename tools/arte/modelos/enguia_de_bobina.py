"""Fonte do modelo da enguia de bobina (PLAN-0029). Gera enguia_de_bobina.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/enguia_de_bobina.py ../../src/main/resources/assets/vaporescama/geo/entity/enguia_de_bobina.geo.json

Enguia longa de ferro escuro em seis segmentos encadeados (cada um filho do anterior, para a onda do nado), cada um
com uma bobina de cobre enrolada e uma faísca acesa por cima: é a brasa que se lê no aviso da descarga. Cabeça chata,
mandíbula e olhos acesos; leque de cauda. Sem parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

SEGMENTOS = 6
COMPRIMENTO = 3.5

e = Esqueleto("enguia_de_bobina")
e.osso("raiz", (0, 0, 0))
e.osso("cabeca", (0, 3, -2), "raiz", cubos=[
    ((-1.75, 1.5, -6), (3.5, 2.5, 4)),        # cabeça chata
    ((-2, 3, -5), (0.5, 1, 1)),               # olhos
    ((1.5, 3, -5), (0.5, 1, 1)),
])
e.osso("mandibula", (0, 1.5, -2.5), "cabeca", cubos=[
    ((-1.5, 0.75, -6), (3, 0.75, 3.5)),
])
pai, z = "raiz", -2.0
for i in range(1, SEGMENTOS + 1):
    afina = 0.15 * (i - 1)                    # o corpo afina para a cauda
    nome = f"seg{i}"
    e.osso(nome, (0, 2.75, z), pai, cubos=[
        ((-1.5 + afina, 1.5 + afina, z), (3 - 2 * afina, 2.5 - 2 * afina, COMPRIMENTO)),
        ((-2 + afina, 1 + afina, z + 1), (4 - 2 * afina, 3.5 - 2 * afina, 1.25)),     # bobina de cobre
        ((-0.5, 4.5 - afina, z + 1.25), (1, 0.5, 0.75)),                             # faísca da bobina
    ])
    pai, z = nome, z + COMPRIMENTO
e.osso("cauda", (0, 2.75, z), pai, cubos=[
    ((-0.25, 1, z), (0.5, 3.5, 3)),           # leque da cauda
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2.5, altura=1)
