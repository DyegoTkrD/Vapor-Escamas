"""Fonte do modelo do andarilho de pistão (PLAN-0037). Gera andarilho_de_pistao.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/andarilho_de_pistao.py ../../src/main/resources/assets/vaporescama/geo/entity/andarilho_de_pistao.geo.json

Montaria construída: bípede alto de pernas de pistão, tipo avestruz de latão. Corpo de ferro em barril com a sela de
couro em cima (o piloto senta a 1,55 bloco: `passengerAttachments` em `Montarias`), caldeirinha de cobre atrás com a
chaminé, pescoço comprido de latão e a cabeça de ferro com o visor aceso. Cada perna é um cilindro de cobre (a coxa) com a
haste de ferro (a canela) e o pé largo de latão. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("andarilho_de_pistao")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 21, 0), "raiz", cubos=[
    ((-4, 18, -6), (8, 6, 11)),               # barril do corpo
    ((-3, 24, -3), (6, 1, 6)),                # sela de couro
])
e.osso("caldeira", (0, 21, 5), "corpo", cubos=[
    ((-2.5, 18.5, 5), (5, 5, 4)),             # caldeirinha atrás
    ((-1.5, 19.5, 9), (3, 3, 0.5)),           # fornalha: brasa
])
e.osso("chamine", (0, 23.5, 7), "caldeira", cubos=[
    ((-1, 23.5, 6), (2, 4, 2)),
])
e.osso("pescoco", (0, 22, -6), "corpo", cubos=[
    ((-1.5, 21, -9), (3, 10, 3)),             # pescoço de latão, inclinado para a frente
])
e.osso("cabeca", (0, 31, -7.5), "pescoco", cubos=[
    ((-2, 30, -12), (4, 3.5, 5)),             # cabeça de ferro
    ((-1, 30.5, -14), (2, 1.5, 2)),           # bico de latão
    ((-2.25, 31.75, -11), (4.5, 1, 1)),       # visor aceso
])
e.lado("coxa", (3, 18, 0), "raiz", None, [
    ((1.75, 10, -1.5), (3, 8, 3)),            # cilindro do pistão
])
e.lado("canela", (3.25, 10, 0), "coxa_esq", None, [
    ((2.5, 1, -0.75), (1.5, 9, 1.5)),         # haste
    ((1.5, 0, -3.5), (3.5, 1, 6)),            # pé largo
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2, altura=2.5)
