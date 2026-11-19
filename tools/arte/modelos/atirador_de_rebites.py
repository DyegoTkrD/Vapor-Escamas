"""Fonte do modelo do atirador de rebites (PLAN-0028). Gera atirador_de_rebites.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/atirador_de_rebites.py ../../src/main/resources/assets/vaporescama/geo/entity/atirador_de_rebites.geo.json

Autômato magro de ferro, escolta do operário de forja: o braço direito é uma rebitadeira (cano de latão, carregador
de cobre), o tanque de ar nas costas alimenta o tiro, e a lente acesa no rosto é a mira. Mirando, o cano fica a uns
1,3 bloco do chão (`AtiradorDeRebites.ALTURA_CANO`). Sem parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("atirador_de_rebites")
e.osso("raiz", (0, 0, 0))
e.lado("coxa", (1.5, 12, 0), "raiz", None, [
    ((0.5, 6, -1), (2, 6, 2)),
])
e.lado("canela", (1.5, 6, 0), "coxa_esq", None, [
    ((0.5, 1, -1), (2, 5, 2)),
    ((0, 0, -2.5), (3, 1, 4)),                # pé
])
e.osso("corpo", (0, 12, 0), "raiz", cubos=[
    ((-3, 12, -2), (6, 2, 4)),                # quadril
    ((-3.5, 14, -2), (7, 9, 4)),              # tronco magro
    ((-2, 15, 2), (4, 7, 3)),                 # tanque de ar nas costas
    ((-0.5, 22, 3), (1, 2, 1)),               # válvula do tanque
    ((-2.5, 22.5, -2.5), (5, 1, 5)),          # gola
])
e.osso("cabeca", (0, 23, 0), "corpo", cubos=[
    ((-2, 23, -2.5), (4, 5, 4)),
    ((0.5, 25, -3), (1.5, 1.5, 1)),           # lente da mira
])
e.osso("braco_esq", (4.5, 22, 0), "corpo", cubos=[
    ((3.5, 13, -1), (2, 9, 2)),
    ((3.5, 20, -1.5), (2.5, 3, 3)),           # ombreira
])
e.osso("braco_dir", (-4.5, 22, 0), "corpo", cubos=[
    ((-6, 20, -1.5), (3, 3, 3)),              # ombro
    ((-5.5, 14, -1), (2, 6, 2)),              # antebraço
])
e.osso("rebitadeira", (-4.5, 14, 0), "braco_dir", cubos=[
    ((-6, 11, -2), (3, 4, 4)),                # corpo da rebitadeira
    ((-5, 7, -1), (1, 4, 1)),                 # cano
    ((-6.5, 12, 1), (1, 2, 2)),               # carregador de rebites
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=2.2)
