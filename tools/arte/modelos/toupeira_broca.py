"""Fonte do modelo da Toupeira-broca (PLAN-0036). Gera toupeira_broca.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/toupeira_broca.py ../../src/main/resources/assets/vaporescama/geo/entity/toupeira_broca.geo.json

Toupeira blindada de uns 6 blocos de comprimento, 3,5 de largura e 3 de altura, do tier 2: corpo baixo de couro com
chapas de ferro rebitadas no dorso (a couraça), cabeça larga com óculos de latão acesos, dois pistões de latão no
pescoço que tocam a broca de aço do focinho, chaminé de cobre nas costas (o motor da broca) e as duas patas da frente
largas, de garras claras (uma parte só, o par). Patas de trás curtas e um toco de cauda. Frente para -Z, lado esquerdo
em +X, 16 px = 1 bloco.

Medidas que o servidor usa (ToupeiraBroca.posicionarPartes): broca de 3,4 a 4,9 blocos à frente, de 1 a 2 de altura
(caixa de 1,2 × 1 a 4,0 à frente e 1 de altura); garras de 1,6 a 3,6 à frente, até ±1,6 de lado e até 0,9 de altura
(caixa de 3,2 × 1 a 2,3 à frente, no chão). Cada parte tem o osso inteiro e o <parte>_toco.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("toupeira_broca")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 20, 4), "raiz", cubos=[
    ((-24, 6, -26), (48, 22, 56)),            # tronco de couro
    ((-20, 28, -22), (40, 6, 48)),            # dorso: arredonda o tronco
    ((-20, 4, -22), (40, 2, 48)),             # ventre
    ((-18, 8, 30), (36, 20, 10)),             # anca
    ((-22, 34, -24), (44, 4, 16)),            # couraça: chapa da frente
    ((-22, 35, -8), (44, 4, 16)),             # couraça: chapa do meio, mais alta
    ((-22, 34, 8), (44, 4, 16)),              # couraça: chapa de trás
    ((-26, 20, -24), (4, 14, 48)),            # couraça: saia esquerda
    ((22, 20, -24), (4, 14, 48)),             # couraça: saia direita
    ((-16, 28, 24), (32, 4, 12)),             # couraça: chapa da anca
])
e.osso("chamine", (0, 39, 0), "corpo", cubos=[
    ((-3, 39, -2), (6, 10, 6)),               # chaminé de cobre do motor
    ((-4, 49, -3), (8, 2, 8)),                # boca da chaminé: brasa
])
e.osso("cauda", (0, 18, 40), "corpo", rot=(-20, 0, 0), cubos=[
    ((-2, 16, 40), (4, 4, 8)),
])
e.osso("cabeca", (0, 20, -26), "corpo", cubos=[
    ((-14, 10, -44), (28, 20, 18)),           # crânio largo
    ((-9, 13, -50), (18, 13, 6)),             # focinho
    ((-13, 24, -45), (8, 6, 2)),              # óculos: aro
    ((5, 24, -45), (8, 6, 2)),
    ((-11, 25, -46), (4, 4, 1)),              # óculos: lente acesa
    ((7, 25, -46), (4, 4, 1)),
])
e.lado("pistao", (8, 22, -40), "cabeca", None, [
    ((6, 22, -54), (3, 3, 14)),               # pistão de latão até a broca
])
e.osso("broca", (0, 24, -52), "cabeca", cubos=[
    ((-8, 16, -54), (16, 16, 4)),             # colar de latão
    ((-7, 17, -58), (14, 14, 4)),             # broca de aço, em degraus até a ponta
    ((-5, 19, -62), (10, 10, 4)),
    ((-4, 20, -66), (8, 8, 4)),
    ((-3, 21, -70), (6, 6, 4)),
    ((-2, 22, -74), (4, 4, 4)),
    ((-1, 23, -78), (2, 2, 4)),
    ((-8, 23, -58), (1, 2, 4)),               # fio da rosca
    ((5, 18, -62), (1, 2, 4)),
    ((-5, 24, -66), (1, 2, 4)),
    ((3, 21, -70), (1, 2, 4)),
])
e.osso("broca_toco", (0, 24, -52), "cabeca", cubos=[
    ((-8, 16, -54), (16, 16, 4)),             # o colar fica; o aço quebrou rente
    ((-6, 18, -56), (12, 12, 2)),
])
# As duas patas da frente: um osso só (a parte é o par), girado inteiro na patada e no mergulho.
e.osso("garras", (0, 14, -28), "corpo", cubos=[
    ((14, 4, -40), (10, 10, 14)),             # braço esquerdo
    ((12, 0, -50), (14, 4, 14)),              # pata esquerda, larga
    ((13, 0, -58), (3, 3, 8)),                # garras esquerdas
    ((18, 0, -58), (3, 3, 8)),
    ((23, 0, -58), (3, 3, 8)),
    ((-24, 4, -40), (10, 10, 14)),            # braço direito
    ((-26, 0, -50), (14, 4, 14)),             # pata direita
    ((-16, 0, -58), (3, 3, 8)),
    ((-21, 0, -58), (3, 3, 8)),
    ((-26, 0, -58), (3, 3, 8)),
])
e.osso("garras_toco", (0, 14, -28), "corpo", cubos=[
    ((14, 4, -40), (10, 10, 14)),
    ((12, 0, -46), (14, 4, 6)),               # pata partida, sem garras
    ((-24, 4, -40), (10, 10, 14)),
    ((-26, 0, -46), (14, 4, 6)),
])
e.lado("pata_tras", (18, 8, 26), "corpo", None, [
    ((14, 0, 20), (10, 8, 12)),
    ((15, 0, 16), (8, 2, 4)),                 # unhas
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=7, altura=4)
