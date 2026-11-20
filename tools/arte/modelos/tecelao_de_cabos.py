"""Fonte do modelo do tecelão de cabos (PLAN-0028). Gera tecelao_de_cabos.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/tecelao_de_cabos.py ../../src/main/resources/assets/vaporescama/geo/entity/tecelao_de_cabos.geo.json

Aranha pequena de latão, fauna da aranha-caldeira: cefalotórax baixo, o abdômen é um carretel de cobre com o cabo de
ferro enrolado, bocal do cabo embaixo da cabeça (por onde ele cospe), presas e oito patas finas. Sem parte quebrável.
Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("tecelao_de_cabos")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 5, 0), "raiz", cubos=[
    ((-3, 3, -4), (6, 4, 6)),                 # cefalotórax
])
e.osso("carretel", (0, 6, 5), "corpo", cubos=[
    ((-3.5, 3, 2), (7, 6, 6)),                # tambor de cobre
    ((-4.5, 2.5, 3), (1, 7, 4)),              # flanges de latão
    ((3.5, 2.5, 3), (1, 7, 4)),
    ((-3, 8.5, 3.5), (6, 1, 3)),              # cabo enrolado por cima
])
e.osso("cabeca", (0, 5, -4), "corpo", cubos=[
    ((-2.5, 3.5, -7), (5, 3, 3)),
    ((-2, 5, -7.5), (1, 1, 1)),               # olhos
    ((1, 5, -7.5), (1, 1, 1)),
    ((-1, 3, -8), (2, 1.5, 1.5)),             # bocal do cabo
])
e.lado("presa", (1.5, 4, -7), "cabeca", None, [
    ((1, 2, -9), (1, 2, 2)),
])
for i, z in enumerate((-3, -1, 1, 3), start=1):
    giro = (-30, -10, 10, 30)[i - 1]
    e.lado(f"perna{i}", (3, 5, z), "corpo", (0, giro, -15), [
        ((3, 5, z - 0.5), (5, 1, 1)),         # coxa
        ((7.5, 0, z - 0.5), (1, 5.5, 1)),     # canela até o chão
    ])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=1)
