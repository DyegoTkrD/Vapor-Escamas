"""Fonte do modelo do soldado autômato (PLAN-0010). Gera soldado_automato.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/soldado_automato.py ../../src/main/resources/assets/vaporescama/geo/entity/soldado_automato.geo.json

Autômato a vapor de uns 2 blocos: corpo de ferro rebitado, caldeira de cobre no peito (parte quebrável, com a fornalha
acesa atrás de uma grade), chaminé nas costas, baioneta no braço esquerdo e martelo de pistão no direito. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("soldado_automato")
e.osso("raiz", (0, 0, 0))
e.lado("coxa", (2.5, 13, 0), "raiz", None, [
    ((0.5, 7, -2), (4, 6, 4)),
])
e.lado("canela", (2.5, 7, 0), "coxa_esq", None, [
    ((1, 1, -1.5), (3, 6, 3)),
    ((0.5, 0, -3), (4, 1, 5)),                # pé
])
e.osso("corpo", (0, 13, 0), "raiz", cubos=[
    ((-4, 13, -2.5), (8, 3, 5)),              # quadril
    ((-5, 16, -3), (10, 10, 6)),              # tronco
])
e.osso("caldeira", (0, 20, -3), "corpo", cubos=[
    ((-3.5, 16, -6), (7, 8, 3)),              # tambor de cobre no peito
])
e.osso("fornalha", (0, 19, -6), "caldeira", cubos=[
    ((-1.5, 17, -7), (3, 3, 1)),              # grade da fornalha: brasa
])
e.osso("caldeira_toco", (0, 20, -3), "corpo", cubos=[
    ((-3.5, 16, -5), (7, 3, 2)),
])
e.osso("chamine", (2.5, 26, 4), "corpo", cubos=[
    ((1.5, 22, 3), (2, 8, 2)),
    ((1, 30, 2.5), (3, 1, 3)),
])
e.osso("cabeca", (0, 26, 0), "corpo", cubos=[
    ((-3, 26, -3), (6, 5, 6)),                # elmo
    ((-2, 28, -4), (4, 1, 1)),                # visor aceso
    ((-0.5, 31, -2.5), (1, 1, 5)),            # crista de latão
])
e.osso("braco_esq", (6, 24, 0), "corpo", cubos=[
    ((5, 22, -2.5), (3, 4, 5)),               # ombreira
    ((5.5, 13, -1.5), (2, 9, 3)),             # braço
])
e.osso("baioneta", (6.5, 14, -1), "braco_esq", cubos=[
    ((6, 13, -10), (1, 2, 9)),                # lâmina presa ao antebraço, para a frente
])
e.osso("braco_dir", (-6, 24, 0), "corpo", cubos=[
    ((-8, 22, -2.5), (3, 4, 5)),
    ((-7.5, 13, -1.5), (2, 9, 3)),
])
e.osso("pistao", (-6.5, 13, 0), "braco_dir", cubos=[
    ((-7.5, 11, -1), (2, 2, 2)),              # haste
    ((-9, 6, -3), (5, 5, 6)),                 # cabeça do martelo de pistão
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2, altura=2.5)
