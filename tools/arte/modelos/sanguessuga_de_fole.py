"""Fonte do modelo da sanguessuga de fole (PLAN-0029). Gera sanguessuga_de_fole.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/sanguessuga_de_fole.py ../../src/main/resources/assets/vaporescama/geo/entity/sanguessuga_de_fole.geo.json

Sanguessuga gorda de couro escuro em anéis, com um fole de couro pregueado nas costas (o bico de latão para trás) e a
ventosa redonda na frente, dentes de osso dentro e olhos acesos em cima. O fole é o que incha no aviso da ventosa. Sem
parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("sanguessuga_de_fole")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 2.5, 0), "raiz", cubos=[
    ((-3, 0.5, -4), (6, 4, 9)),               # corpo gordo
    ((-3.25, 0.25, -1.5), (6.5, 4.5, 1)),     # anéis
    ((-3.25, 0.25, 2), (6.5, 4.5, 1)),
])
e.osso("cabeca", (0, 2.5, -4), "corpo", cubos=[
    ((-2, 0.5, -6), (4, 4, 2)),               # ventosa
    ((-1, 1.5, -6.25), (2, 2, 0.25)),         # boca com os dentes
    ((-1.75, 4, -5.5), (0.75, 0.75, 0.75)),   # olhos
    ((1, 4, -5.5), (0.75, 0.75, 0.75)),
])
e.osso("fole", (0, 4.5, 0.5), "corpo", cubos=[
    ((-2, 4.5, -2), (4, 2, 5)),               # fole de couro
    ((-2.25, 5, -1), (4.5, 0.5, 0.5)),        # pregas
    ((-2.25, 5, 1), (4.5, 0.5, 0.5)),
    ((-0.5, 5, 3), (1, 1, 2)),                # bico de latão
])
e.osso("cauda", (0, 2.5, 5), "corpo", cubos=[
    ((-2, 1, 5), (4, 3, 3)),
    ((-1.5, 1.25, 8), (3, 2.5, 1)),           # ventosa de trás
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1, altura=1)
