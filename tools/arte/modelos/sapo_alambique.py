"""Fonte do modelo do sapo-alambique (PLAN-0028). Gera sapo_alambique.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/sapo_alambique.py ../../src/main/resources/assets/vaporescama/geo/entity/sapo_alambique.geo.json

Sapo atarracado de cobre, fauna do leviatã de rio, com um alambique nas costas (a parte quebrável, pouca vida e sem
dureza): o bulbo de vidro sobre uma fornalhinha acesa, o gargalo e a serpentina de latão. O bulbo vai de 0,56 a 0,88 de
altura e o alto do gargalo a 1,06, um pouco atrás do meio do corpo: a caixa da parte em `SapoAlambique` sai daqui.
Quebrado, sobra a base. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("sapo_alambique")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 4, 0), "raiz", cubos=[
    ((-6, 2, -5), (12, 7, 12)),               # corpo atarracado
    ((-4, 9, -3), (2, 1, 3)),                 # placas de latão no dorso
    ((2, 9, -3), (2, 1, 3)),
])
e.osso("cabeca", (0, 6, -5), "corpo", cubos=[
    ((-5, 3, -9), (10, 5, 5)),
    ((-4.5, 7.5, -8), (2, 2, 2)),             # olhos no alto da cabeça
    ((2.5, 7.5, -8), (2, 2, 2)),
    ((-3, 2, -8.5), (6, 1.5, 4)),             # papo
    ((-4, 4.5, -9.5), (8, 0.5, 0.5)),         # linha da boca
])
e.lado("pata", (5, 3, -4), "corpo", None, [
    ((5, 0, -5), (2, 4, 2)),
])
e.lado("coxa", (5, 4, 3), "corpo", None, [
    ((5, 1, 1), (3, 4, 6)),                   # coxa traseira grossa
    ((5, 0, -1), (4, 1, 4)),                  # pé
])
e.osso("alambique", (0, 9, 2), "corpo", cubos=[
    ((-2, 8.5, 0), (4, 1, 4)),                # fornalhinha acesa
    ((-3, 9.5, -1), (6, 4.5, 6)),             # bulbo de vidro
    ((-1, 14, 1), (2, 3, 2)),                 # gargalo
    ((-0.5, 16, 3), (1, 1, 5)),               # serpentina para trás
    ((-0.5, 12, 7.5), (1, 4, 1)),             # descida da serpentina
])
e.osso("alambique_toco", (0, 9, 2), "corpo", cubos=[
    ((-3, 8.5, -1), (6, 1.5, 6)),             # o que sobra: a base queimada
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=1.5)
