"""Fonte do modelo do caranguejo-escafandro (PLAN-0029). Gera caranguejo_escafandro.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/caranguejo_escafandro.py ../../src/main/resources/assets/vaporescama/geo/entity/caranguejo_escafandro.geo.json

Caranguejo de ferro baixo e largo com um casco de escafandro de latão nas costas (a parte quebrável `carapaca`, dureza
3: escotilhas de vidro, parafusos e a válvula em cima), olhos em pedúnculo, quatro pares de patas, uma pinça hidráulica
grande à direita (com o cilindro de latão) e uma garra pequena à esquerda. O casco vai de 0,44 a 0,84 de altura e de
0,25 à frente a 0,25 atrás do meio: a caixa da parte em `CaranguejoEscafandro` sai daqui. Quebrado, sobra o anel da
base. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("caranguejo_escafandro")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 5, 0), "raiz", cubos=[
    ((-7, 3, -5), (14, 4, 10)),               # corpo baixo e largo
    ((-6, 2.5, -4), (12, 0.5, 8)),            # ventre
])
e.osso("carapaca", (0, 7, 0), "corpo", cubos=[
    ((-5, 7, -4), (10, 5.5, 8)),              # casco de escafandro
    ((-2, 8.5, -4.25), (4, 3, 0.25)),         # escotilha da frente
    ((-5.25, 8.5, -1.5), (0.25, 2.5, 3)),     # escotilhas dos lados
    ((5, 8.5, -1.5), (0.25, 2.5, 3)),
    ((-5.5, 7, -4.5), (11, 1, 9)),            # anel de parafusos da base
    ((-1, 12.5, -1), (2, 1.5, 2)),            # válvula em cima
    ((-0.5, 14, -0.5), (1, 0.5, 1)),
])
e.osso("carapaca_toco", (0, 7, 0), "corpo", cubos=[
    ((-5.5, 7, -4.5), (11, 1.5, 9)),          # o que sobra: o anel da base
])
e.lado("olho", (2, 7, -4.5), "corpo", (-10, 0, 0), [
    ((1.5, 7, -5), (1, 3, 1)),                # pedúnculo
    ((1.25, 10, -5.25), (1.5, 1.5, 1.5)),     # olho aceso
])
e.osso("pinca", (-6.5, 5.5, -4), "corpo", cubos=[
    ((-10, 4, -9), (3.5, 3, 5.5)),            # braço
    ((-9.75, 7, -8), (1.5, 1.5, 4)),          # cilindro hidráulico de latão
    ((-11.5, 5, -14), (5.5, 2.5, 5)),         # mandíbula de cima da pinça
])
e.osso("pinca_dedo", (-9, 5, -9), "pinca", cubos=[
    ((-11.5, 2.5, -14), (5.5, 2, 5)),         # dedo de baixo, que abre
])
e.osso("garra", (6.5, 5.5, -4), "corpo", cubos=[
    ((6.5, 4.5, -8), (2.5, 2, 4)),
    ((6.5, 4.5, -11), (3, 2, 3)),
])
for i, z in enumerate((-3, -1, 1, 3), start=1):
    e.lado(f"pata{i}", (7, 5, z), "corpo", (0, 0, -25), [
        ((7, 4.5, z - 0.5), (5, 1, 1)),       # coxa
        ((11.5, 0, z - 0.5), (1, 5, 1)),      # canela até o chão
    ])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2.5, altura=1.5)
